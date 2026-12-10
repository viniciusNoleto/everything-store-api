package noleto.vinicius.a.everything.store.api.modules.inventory;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import noleto.vinicius.a.everything.store.api.modules.inventory.commands.ExpireStockReservations;
import noleto.vinicius.a.everything.store.api.modules.payment.FakePixGateway;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.ApplyChargeStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O ciclo da reserva de estoque: reservar no checkout, baixar no pagamento, liberar no cancelamento ou no prazo. */
class StockReservationApiTest extends IntegrationTest {

    static final String PICKUP_POINT = "01938f4e-6a00-7000-8000-000000000001";

    @Autowired
    FakePixGateway gateway;

    @Autowired
    ApplyChargeStatus applyChargeStatus;

    @Autowired
    ExpireStockReservations expireStockReservations;

    String admin;
    String variant;

    @BeforeEach
    void setUp() throws Exception {
        gateway.reset();
        admin = adminToken();
        variant = createSimpleProduct(admin, "Luminária", "80.00", 2);
    }

    String customer(String email, int quantity) throws Exception {
        String token = cookie(register(email), ACCESS_COOKIE);
        perform(post("/api/cart/items"), token, """
            {"variant_id": "%s", "quantity": %d}
            """.formatted(variant, quantity)).andExpect(status().isOk());
        return token;
    }

    String checkout(String token) throws Exception {
        String json = perform(post("/api/orders"), token, """
            {"fulfillment_method": "pickup", "pickup_point_id": "%s"}
            """.formatted(PICKUP_POINT))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();

        return JsonPath.read(json, "$.id");
    }

    String reservationStatus(String orderId) {
        return jdbc.queryForObject("select status from stock_reservations where order_id = ?::uuid", String.class, orderId);
    }

    /** O prazo da reserva passou (o pedido continua esperando o Pix: o PSP ainda não disse nada). */
    void expireReservation(String orderId) {
        jdbc.update("update stock_reservations set expires_at = now() - interval '1 second' where order_id = ?::uuid", orderId);
    }

    void pspPays(String orderId) {
        applyChargeStatus.handle(gateway.settle(orderId.replace("-", ""), "paid"));
    }

    String orderStatus(String orderId) {
        return jdbc.queryForObject("select status from orders where id = ?::uuid", String.class, orderId);
    }

    @Test
    void reservedUnitsDisappearForOtherCustomersButStayOnHand() throws Exception {
        String late = customer("tarde@example.com", 1);
        String first = customer("primeiro@example.com", 2);

        String orderId = checkout(first);

        assertThat(reservationStatus(orderId)).isEqualTo("active");
        assertThat(onHandStock(variant)).isEqualTo(2);
        assertThat(availableStock(variant)).isEqualTo(0);

        perform(get("/api/products"), null, null)
            .andExpect(jsonPath("$.items[0].total_stock").value(0))
            .andExpect(jsonPath("$.items[0].in_stock").value(false));

        // Quem já tinha no carrinho vê o item indisponível e o checkout recusa.
        perform(get("/api/cart"), late, null)
            .andExpect(jsonPath("$.items[0].stock").value(0))
            .andExpect(jsonPath("$.has_unavailable_items").value(true));
        perform(post("/api/orders"), late, """
            {"fulfillment_method": "pickup", "pickup_point_id": "%s"}
            """.formatted(PICKUP_POINT))
            .andExpect(status().isConflict());

        // Quem chega agora nem consegue pôr no carrinho.
        String other = cookie(register("outro@example.com"), ACCESS_COOKIE);
        perform(post("/api/cart/items"), other, """
            {"variant_id": "%s", "quantity": 1}
            """.formatted(variant))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.message").value("Esta opção está esgotada."));
    }

    @Test
    void confirmedPaymentTakesTheReservedUnitsFromStockOnce() throws Exception {
        String orderId = checkout(customer("cliente@example.com", 2));

        pspPays(orderId);
        // Webhook repetido / conciliação: não baixa de novo.
        pspPays(orderId);

        assertThat(orderStatus(orderId)).isEqualTo("paid");
        assertThat(reservationStatus(orderId)).isEqualTo("committed");
        assertThat(onHandStock(variant)).isEqualTo(0);
        assertThat(availableStock(variant)).isEqualTo(0);
    }

    @Test
    void cancellingReleasesTheReservation() throws Exception {
        String customer = customer("cliente@example.com", 2);
        String orderId = checkout(customer);

        perform(post("/api/orders/" + orderId + "/cancel"), customer, null).andExpect(status().isOk());

        assertThat(reservationStatus(orderId)).isEqualTo("released");
        assertThat(onHandStock(variant)).isEqualTo(2);
        assertThat(availableStock(variant)).isEqualTo(2);
    }

    @Test
    void expiredPixExpiresTheReservation() throws Exception {
        String orderId = checkout(customer("cliente@example.com", 2));

        applyChargeStatus.handle(gateway.settle(orderId.replace("-", ""), "expired"));

        assertThat(orderStatus(orderId)).isEqualTo("expired");
        assertThat(reservationStatus(orderId)).isEqualTo("expired");
        assertThat(availableStock(variant)).isEqualTo(2);
    }

    @Test
    void anAbandonedReservationFreesTheUnitsForAnotherCustomerWhenItsTimeRunsOut() throws Exception {
        String abandoned = checkout(customer("desistiu@example.com", 2));
        assertThat(availableStock(variant)).isEqualTo(0);

        expireReservation(abandoned);

        // Sem esperar a varredura nem o PSP: o disponível já ignora a reserva vencida.
        assertThat(orderStatus(abandoned)).isEqualTo("awaiting_payment");
        assertThat(availableStock(variant)).isEqualTo(2);

        String buyer = customer("comprou@example.com", 2);
        String bought = checkout(buyer);

        assertThat(availableStock(variant)).isEqualTo(0);
        assertThat(onHandStock(variant)).isEqualTo(2);

        // A varredura só arruma o status da vencida; a nova segue ativa.
        assertThat(expireStockReservations.handle()).isEqualTo(1);
        assertThat(reservationStatus(abandoned)).isEqualTo("expired");
        assertThat(reservationStatus(bought)).isEqualTo("active");
        assertThat(expireStockReservations.handle()).isZero();

        pspPays(bought);
        assertThat(onHandStock(variant)).isEqualTo(0);
    }

    @Test
    void aLatePaymentStillBuysTheUnitsWhenNobodyTookThem() throws Exception {
        String orderId = checkout(customer("cliente@example.com", 2));
        expireReservation(orderId);
        expireStockReservations.handle();

        pspPays(orderId);

        assertThat(orderStatus(orderId)).isEqualTo("paid");
        assertThat(reservationStatus(orderId)).isEqualTo("committed");
        assertThat(onHandStock(variant)).isEqualTo(0);
    }

    @Test
    void aLatePaymentNeverOversellsUnitsAnotherCustomerAlreadyReserved() throws Exception {
        String late = checkout(customer("atrasado@example.com", 2));
        expireReservation(late);
        String onTime = checkout(customer("pontual@example.com", 2));

        pspPays(late);

        // O PSP recebeu, mas as unidades são do outro: o pedido não é pago e o pagamento fica marcado para estorno.
        assertThat(orderStatus(late)).isEqualTo("expired");
        assertThat(jdbc.queryForObject("select status from payments where order_id = ?::uuid", String.class, late)).isEqualTo("paid");
        assertThat(jdbc.queryForObject("select last_error from payments where order_id = ?::uuid", String.class, late)).isEqualTo("paid_without_stock");
        assertThat(reservationStatus(late)).isEqualTo("expired");
        assertThat(reservationStatus(onTime)).isEqualTo("active");
        assertThat(onHandStock(variant)).isEqualTo(2);

        pspPays(onTime);
        assertThat(orderStatus(onTime)).isEqualTo("paid");
        assertThat(onHandStock(variant)).isEqualTo(0);
    }

    @Test
    void adminSetsTheAvailableStockAndOpenReservationsAreKept() throws Exception {
        String customer = customer("cliente@example.com", 2);
        String orderId = checkout(customer);
        String productId = jdbc.queryForObject("select product_id::text from product_variants where id = ?::uuid", String.class, variant);

        perform(put("/api/products/" + productId + "/variants/" + variant), admin, """
            {"attributes": {}, "price": 80.00, "stock": 10}
            """)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stock").value(10));

        assertThat(availableStock(variant)).isEqualTo(10);
        assertThat(onHandStock(variant)).isEqualTo(12);

        perform(post("/api/orders/" + orderId + "/cancel"), customer, null).andExpect(status().isOk());
        assertThat(availableStock(variant)).isEqualTo(12);
    }

    @Test
    void theReservationFollowsAPixCreatedLaterThanTheOrder() throws Exception {
        gateway.outage(true);
        String customer = customer("cliente@example.com", 1);
        String orderId = checkout(customer);
        gateway.outage(false);

        // O PSP voltou bem depois: a cobrança criada agora vence mais tarde que o prazo do pedido.
        jdbc.update("update stock_reservations set expires_at = now() + interval '5 seconds' where order_id = ?::uuid", orderId);
        perform(post("/api/orders/" + orderId + "/payment"), customer, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.payment.status").value("pending"));

        Instant reservedUntil = jdbc.queryForObject("select expires_at from stock_reservations where order_id = ?::uuid", Timestamp.class, orderId).toInstant();
        Instant pixExpiresAt = gateway.charge(orderId.replace("-", "")).orElseThrow().expiresAt();
        assertThat(reservedUntil).isAfterOrEqualTo(pixExpiresAt);
    }
}
