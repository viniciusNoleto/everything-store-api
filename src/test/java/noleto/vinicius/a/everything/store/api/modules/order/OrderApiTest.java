package noleto.vinicius.a.everything.store.api.modules.order;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import noleto.vinicius.a.everything.store.api.modules.payment.FakePixGateway;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.ReconcilePayments;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderApiTest extends IntegrationTest {

    static final String PICKUP_POINT = "01938f4e-6a00-7000-8000-000000000001";

    @Autowired
    FakePixGateway gateway;

    @Autowired
    ReconcilePayments reconcilePayments;

    String customer;
    String variant;

    @BeforeEach
    void setUp() throws Exception {
        gateway.reset();
        variant = createSimpleProduct(adminToken(), "Caneca", "19.90", 5);
        customer = customerToken();
        perform(post("/api/cart/items"), customer, """
            {"variant_id": "%s", "quantity": 2}
            """.formatted(variant)).andExpect(status().isOk());
    }

    String checkout() throws Exception {
        String json = perform(post("/api/orders"), customer, """
            {"fulfillment_method": "pickup", "pickup_point_id": "%s"}
            """.formatted(PICKUP_POINT))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();

        return JsonPath.read(json, "$.id");
    }

    static String txid(String orderId) {
        return orderId.replace("-", "");
    }

    int onHand() {
        return onHandStock(variant);
    }

    int available() throws Exception {
        return availableStock(variant);
    }

    @Test
    void fulfillmentOptionsOfferPickupAndAnnounceDeliveryIsOff() throws Exception {
        perform(get("/api/fulfillment-options"), null, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].method").value("pickup"))
            .andExpect(jsonPath("$[0].available").value(true))
            .andExpect(jsonPath("$[0].pickup_points[0].city").value("São Paulo"))
            .andExpect(jsonPath("$[1].method").value("delivery"))
            .andExpect(jsonPath("$[1].available").value(false))
            .andExpect(jsonPath("$[1].unavailable_reason", startsWith("A entrega em casa está temporariamente indisponível")));
    }

    @Test
    void checkoutReservesStockCreatesThePixAndEmptiesTheCart() throws Exception {
        String orderId = checkout();

        perform(get("/api/orders/" + orderId), customer, null)
            .andExpect(jsonPath("$.status").value("awaiting_payment"))
            .andExpect(jsonPath("$.total").value(39.8))
            .andExpect(jsonPath("$.items[0].product_name").value("Caneca"))
            .andExpect(jsonPath("$.fulfillment.method").value("pickup"))
            .andExpect(jsonPath("$.fulfillment.status").value("pending"))
            .andExpect(jsonPath("$.fulfillment.pickup_point.street").value("Rua das Coisas Todas"))
            .andExpect(jsonPath("$.payment.status").value("pending"))
            .andExpect(jsonPath("$.payment.amount").value(39.8))
            .andExpect(jsonPath("$.payment.qr_code", startsWith("000201")));

        assertThat(gateway.charge(txid(orderId)).orElseThrow().amount()).isEqualTo(3980);
        // Reservado: sai do disponível na hora, mas o físico só baixa com o pagamento.
        assertThat(onHand()).isEqualTo(5);
        assertThat(available()).isEqualTo(3);
        perform(get("/api/cart"), customer, null).andExpect(jsonPath("$.items", hasSize(0)));
        perform(get("/api/orders"), customer, null)
            .andExpect(jsonPath("$.total_items").value(1))
            .andExpect(jsonPath("$.items[0].id").value(orderId));
    }

    @Test
    void checkoutRefusesDeliveryAnEmptyCartAndMissingStock() throws Exception {
        perform(post("/api/orders"), customer, """
            {"fulfillment_method": "delivery"}
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.message", startsWith("A entrega em casa está temporariamente indisponível")));

        perform(post("/api/orders"), customer, """
            {"fulfillment_method": "pickup"}
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors.pickup_point_id").exists());

        jdbc.update("update product_variants set stock = 1 where id = ?::uuid", variant);
        perform(post("/api/orders"), customer, """
            {"fulfillment_method": "pickup", "pickup_point_id": "%s"}
            """.formatted(PICKUP_POINT))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message", startsWith("Sem estoque suficiente para: Caneca")));

        String other = cookie(register("vazio@example.com"), ACCESS_COOKIE);
        perform(post("/api/orders"), other, """
            {"fulfillment_method": "pickup", "pickup_point_id": "%s"}
            """.formatted(PICKUP_POINT))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.message").value("Seu carrinho está vazio."));
    }

    @Test
    void paymentConfirmedByThePspPaysTheOrderOnTheNextRead() throws Exception {
        String orderId = checkout();
        gateway.settle(txid(orderId), "paid");
        // Webhook perdido: a leitura do pedido consulta o PSP (a última consulta é "velha" para o teste).
        jdbc.update("update payments set last_synced_at = now() - interval '1 hour'");

        perform(get("/api/orders/" + orderId), customer, null)
            .andExpect(jsonPath("$.status").value("paid"))
            .andExpect(jsonPath("$.payment.status").value("paid"))
            .andExpect(jsonPath("$.fulfillment.status").value("preparing"))
            .andExpect(jsonPath("$.paid_at").isNotEmpty());

        assertThat(onHand()).isEqualTo(3);
        assertThat(available()).isEqualTo(3);
    }

    @Test
    void expiredPixReturnsTheStockThroughReconciliation() throws Exception {
        String orderId = checkout();
        gateway.settle(txid(orderId), "expired");
        jdbc.update("update payments set last_synced_at = now() - interval '1 hour'");

        assertThat(reconcilePayments.handle()).isEqualTo(1);

        perform(get("/api/orders/" + orderId), customer, null)
            .andExpect(jsonPath("$.status").value("expired"))
            .andExpect(jsonPath("$.fulfillment.status").value("cancelled"))
            .andExpect(jsonPath("$.cancelled_at").isNotEmpty());
        assertThat(onHand()).isEqualTo(5);
        assertThat(available()).isEqualTo(5);

        // Repetir não devolve o estoque duas vezes.
        jdbc.update("update payments set last_synced_at = now() - interval '1 hour'");
        reconcilePayments.handle();
        assertThat(onHand()).isEqualTo(5);
        assertThat(available()).isEqualTo(5);
    }

    @Test
    void pspDownAtCheckoutKeepsTheOrderAndRetryCreatesTheSameCharge() throws Exception {
        gateway.outage(true);
        String orderId = checkout();

        perform(get("/api/orders/" + orderId), customer, null)
            .andExpect(jsonPath("$.payment.status").value("creating"))
            .andExpect(jsonPath("$.payment.qr_code").doesNotExist());

        perform(post("/api/orders/" + orderId + "/payment"), customer, null)
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("Não conseguimos falar com o banco agora. Tente de novo em instantes."));

        gateway.outage(false);
        perform(post("/api/orders/" + orderId + "/payment"), customer, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.payment.status").value("pending"));
        perform(post("/api/orders/" + orderId + "/payment"), customer, null).andExpect(status().isOk());

        assertThat(gateway.createCalls()).isEqualTo(1);
    }

    @Test
    void customerCancelsAPendingOrder() throws Exception {
        String orderId = checkout();

        perform(post("/api/orders/" + orderId + "/cancel"), customer, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("cancelled"))
            .andExpect(jsonPath("$.payment.status").value("cancelled"));

        assertThat(gateway.charge(txid(orderId)).orElseThrow().status()).isEqualTo("cancelled");
        assertThat(onHand()).isEqualTo(5);
        assertThat(available()).isEqualTo(5);

        perform(post("/api/orders/" + orderId + "/cancel"), customer, null)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Este pedido não pode mais ser cancelado."));
    }

    @Test
    void cancellingAnOrderThePspAlreadyPaidKeepsItPaid() throws Exception {
        String orderId = checkout();
        gateway.settle(txid(orderId), "paid");

        perform(post("/api/orders/" + orderId + "/cancel"), customer, null)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("O pagamento deste pedido já foi confirmado, então ele não pode ser cancelado."));

        perform(get("/api/orders/" + orderId), customer, null).andExpect(jsonPath("$.status").value("paid"));
        assertThat(onHand()).isEqualTo(3);
        assertThat(available()).isEqualTo(3);
    }

    @Test
    void cancellingWhenTheChargeWasNeverCreatedCancelsLocally() throws Exception {
        gateway.outage(true);
        String orderId = checkout();
        gateway.outage(false);
        // A cobrança não existe no PSP: o cancelamento é só daqui (sem criar nada lá).
        jdbc.update("update payments set last_synced_at = now()");

        perform(post("/api/orders/" + orderId + "/cancel"), customer, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("cancelled"));
        assertThat(gateway.charge(txid(orderId))).isEmpty();
        assertThat(onHand()).isEqualTo(5);
        assertThat(available()).isEqualTo(5);
    }

    @Test
    void ordersAreOnlyVisibleToTheirOwner() throws Exception {
        String orderId = checkout();
        String other = cookie(register("outra@example.com"), ACCESS_COOKIE);

        perform(get("/api/orders/" + orderId), other, null).andExpect(status().isNotFound());
        perform(post("/api/orders/" + orderId + "/cancel"), other, null).andExpect(status().isNotFound());
        perform(get("/api/orders"), other, null).andExpect(jsonPath("$.total_items").value(0));
        perform(get("/api/orders"), null, null).andExpect(status().isUnauthorized());
    }
}
