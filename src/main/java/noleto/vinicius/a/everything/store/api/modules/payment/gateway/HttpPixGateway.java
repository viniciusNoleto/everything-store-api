package noleto.vinicius.a.everything.store.api.modules.payment.gateway;

import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.payment.PixProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Cliente HTTP do mocked-payment-gateway. As rotas de integração respondem `{ success, code, data }` (sem mensagem),
 * valores em centavos e JSON em snake_case. O corpo é lido como árvore (o JSON da loja também é snake_case, mas este
 * contrato é do PSP e fica escrito aqui, campo a campo).
 */
@Slf4j
@Component
public class HttpPixGateway implements PixGateway {

    private final RestClient client;
    private final JsonMapper json;

    public HttpPixGateway(PixProperties properties, JsonMapper json) {
        Duration timeout = Duration.ofMillis(properties.timeoutMs());
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
            // HTTP/1.1: o upgrade para h2c (padrão do HttpClient em http://) derruba a conexão com o servidor Node do PSP.
            HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout).build()
        );
        requestFactory.setReadTimeout(timeout);

        this.json = json;
        this.client = RestClient.builder()
            .baseUrl(properties.baseUrl() == null ? "" : properties.baseUrl())
            .requestFactory(requestFactory)
            .defaultHeader("Authorization", "Bearer " + properties.apiKey())
            .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
            .build();
    }

    @Override
    public GatewayCharge createCharge(CreateChargeCommand command) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("txid", command.txid());
        body.put("amount", command.amount());
        body.put("expires_in", command.expiresIn());
        body.put("description", command.description());
        body.put("external_reference", command.externalReference());

        Map<String, Object> payer = new LinkedHashMap<>();
        if (command.payerName() != null) {
            payer.put("name", command.payerName());
        }
        if (command.payerDocument() != null) {
            payer.put("document", command.payerDocument());
        }
        if (!payer.isEmpty()) {
            body.put("payer", payer);
        }

        Reply reply = send(() -> client.post()
            .uri("/api/charges")
            .header("Idempotency-Key", command.txid())
            .contentType(MediaType.APPLICATION_JSON)
            .body(json.writeValueAsString(body)));

        // 201 criada, 200 repetição da mesma (Idempotency-Key).
        if (reply.status().is2xxSuccessful()) {
            return charge(reply.data());
        }

        throw reply.failure();
    }

    @Override
    public Optional<GatewayCharge> findCharge(String txid) {
        Reply reply = send(() -> client.get().uri("/api/charges/{txid}", txid));

        if (reply.status().is2xxSuccessful()) {
            return Optional.of(charge(reply.data()));
        }

        if (reply.status().value() == 404) {
            return Optional.empty();
        }

        throw reply.failure();
    }

    @Override
    public CancelChargeResult cancelCharge(String txid) {
        Reply reply = send(() -> client.patch().uri("/api/charges/{txid}/cancel", txid));

        if (reply.status().is2xxSuccessful()) {
            return CancelChargeResult.cancelled(charge(reply.data()));
        }

        if (reply.status().value() == 404) {
            return CancelChargeResult.notFound();
        }

        if (reply.status().value() == 409) {
            return CancelChargeResult.notPending();
        }

        throw reply.failure();
    }

    private record Reply(HttpStatusCode status, String code, JsonNode data) {

        PixGatewayException failure() {
            return new PixGatewayException(status.value(), code, null);
        }
    }

    private Reply send(java.util.function.Supplier<RestClient.RequestHeadersSpec<?>> request) {
        try {
            return request.get().exchange((req, response) -> {
                String raw = new String(response.getBody().readAllBytes());
                JsonNode root = raw.isBlank() ? json.createObjectNode() : json.readTree(raw);
                String code = root.path("code").isString() ? root.path("code").asString() : null;

                return new Reply(response.getStatusCode(), code, root.path("data"));
            });
        } catch (RestClientException | tools.jackson.core.JacksonException exception) {
            log.warn("pix.gateway_unreachable error={}", exception.getMessage());
            throw new PixGatewayException(0, null, exception);
        }
    }

    private static GatewayCharge charge(JsonNode data) {
        return new GatewayCharge(
            data.path("txid").asString(),
            data.path("status").asString(),
            data.path("amount").asLong(),
            text(data, "qr_code"),
            instant(data, "expires_at"),
            instant(data, "paid_at"),
            text(data, "e2e_id")
        );
    }

    private static String text(JsonNode data, String field) {
        JsonNode node = data.path(field);
        return node.isString() ? node.asString() : null;
    }

    private static Instant instant(JsonNode data, String field) {
        String value = text(data, field);
        return value == null ? null : Instant.parse(value);
    }
}
