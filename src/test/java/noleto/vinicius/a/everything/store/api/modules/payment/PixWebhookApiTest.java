package noleto.vinicius.a.everything.store.api.modules.payment;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PixWebhookApiTest extends IntegrationTest {

    @Autowired
    FakePixGateway gateway;

    @Autowired
    JdbcTemplate jdbc;

    String orderId;
    String txid;

    @BeforeEach
    void setUp() throws Exception {
        gateway.reset();
        String variant = createSimpleProduct(adminToken(), "Caneca", "10.00", 3);
        String customer = customerToken();
        perform(post("/api/cart/items"), customer, """
            {"variant_id": "%s"}
            """.formatted(variant));
        String json = perform(post("/api/orders"), customer, """
            {"fulfillment_method": "pickup", "pickup_point_id": "01938f4e-6a00-7000-8000-000000000001"}
            """).andReturn().getResponse().getContentAsString();
        orderId = JsonPath.read(json, "$.id");
        txid = orderId.replace("-", "");
    }

    String event(String id, String name) {
        return """
            {"id": "%s", "event": "%s", "created_at": "2026-12-09T12:00:00Z", "data": {"txid": "%s"}}
            """.formatted(id, name, txid);
    }

    ResultActions send(String body, String signature) throws Exception {
        var request = post("/api/payments/pix/webhook").contentType(MediaType.APPLICATION_JSON).content(body);
        if (signature != null) {
            request.header("X-Webhook-Signature", signature);
        }
        return mvc.perform(request);
    }

    String sign(String body, long at) {
        return WebhookSignature.sign(body.getBytes(StandardCharsets.UTF_8), WEBHOOK_SECRET, at);
    }

    String orderStatus() {
        return jdbc.queryForObject("select status from orders where id = ?::uuid", String.class, orderId);
    }

    @Test
    void signedPaidWebhookPaysTheOrderUsingThePspAsTheSourceOfTruth() throws Exception {
        gateway.settle(txid, "paid");
        String body = event("evt-1", "charge.paid");

        send(body, sign(body, Instant.now().getEpochSecond())).andExpect(status().isNoContent());
        assertThat(orderStatus()).isEqualTo("paid");

        // Duplicata (mesmo X-Webhook-Id): 2xx sem efeito.
        send(body, sign(body, Instant.now().getEpochSecond())).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from payment_webhook_events", Integer.class)).isEqualTo(1);
    }

    @Test
    void webhookBodyIsNotTrusted() throws Exception {
        // O corpo diz "pago", mas o PSP diz que a cobrança segue pendente.
        String body = event("evt-2", "charge.paid");

        send(body, sign(body, Instant.now().getEpochSecond())).andExpect(status().isNoContent());
        assertThat(orderStatus()).isEqualTo("awaiting_payment");
    }

    @Test
    void invalidOrOldSignaturesAreRejected() throws Exception {
        gateway.settle(txid, "paid");
        String body = event("evt-3", "charge.paid");

        send(body, null).andExpect(status().isUnauthorized());
        send(body, "t=" + Instant.now().getEpochSecond() + ",v1=deadbeef").andExpect(status().isUnauthorized());
        send(body, sign(body, Instant.now().getEpochSecond() - 600)).andExpect(status().isUnauthorized());
        send(body.replace("evt-3", "evt-x"), sign(body, Instant.now().getEpochSecond())).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/payments/pix/webhook").contentType(MediaType.APPLICATION_JSON).content(body)
                .header("X-Webhook-Token", WEBHOOK_SECRET))
            .andExpect(status().isNoContent());
        assertThat(orderStatus()).isEqualTo("paid");
    }

    @Test
    void pspDownWhileConfirmingAsksForARetry() throws Exception {
        gateway.settle(txid, "paid");
        gateway.outage(true);
        String body = event("evt-4", "charge.paid");

        send(body, sign(body, Instant.now().getEpochSecond())).andExpect(status().isServiceUnavailable());
        assertThat(orderStatus()).isEqualTo("awaiting_payment");

        gateway.outage(false);
        send(body, sign(body, Instant.now().getEpochSecond())).andExpect(status().isNoContent());
        assertThat(orderStatus()).isEqualTo("paid");
    }

    @Test
    void unknownChargesAndPixWithoutChargeAreAcknowledged() throws Exception {
        String unknown = """
            {"id": "evt-5", "event": "charge.paid", "data": {"txid": "abcdefghijabcdefghijabcdefgh"}}
            """;
        send(unknown, sign(unknown, Instant.now().getEpochSecond())).andExpect(status().isNoContent());

        String pix = """
            {"id": "evt-6", "event": "pix.received", "data": {"e2e_id": "E123"}}
            """;
        send(pix, sign(pix, Instant.now().getEpochSecond())).andExpect(status().isNoContent());
    }
}
