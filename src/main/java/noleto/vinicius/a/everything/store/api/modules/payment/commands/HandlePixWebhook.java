package noleto.vinicius.a.everything.store.api.modules.payment.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import noleto.vinicius.a.everything.store.api.modules.payment.PixProperties;
import noleto.vinicius.a.everything.store.api.modules.payment.WebhookSignature;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGatewayException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

/**
 * Webhook do PSP. Confere a assinatura (401 se não vale) e trata cada evento uma vez só (`X-Webhook-Id`, igual entre
 * duplicatas e retentativas). Para os eventos de cobrança não confia no corpo: consulta a cobrança no PSP (a fonte da
 * verdade), o que serve aos dois modos de payload (`full` e `minimal`) e a eventos fora de ordem. PSP fora do ar
 * na consulta → 503, e ele tenta de novo depois.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HandlePixWebhook {

    private final PixProperties properties;
    private final PaymentRepository payments;
    private final SyncPayment syncPayment;
    private final JsonMapper json;
    private final TransactionTemplate transaction;

    public record Headers(String signature, String token, String webhookId) {
    }

    public void handle(Headers headers, byte[] body) {
        boolean authentic = WebhookSignature.isValid(
            headers.signature(), headers.token(), body, properties.webhookSecret(),
            Instant.now().getEpochSecond(), properties.webhookToleranceSeconds()
        );

        if (!authentic) {
            log.warn("payment.webhook_rejected webhook_id={}", headers.webhookId());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Assinatura do webhook inválida.");
        }

        JsonNode root;
        try {
            root = json.readTree(body);
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido.");
        }

        String id = root.path("id").isString() ? root.path("id").asString() : headers.webhookId();
        String event = root.path("event").asString("");
        JsonNode data = root.path("data");
        String txid = data.path("txid").isString() ? data.path("txid").asString() : null;

        if (id == null || id.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Webhook sem identificador.");
        }

        if (payments.webhookEventExists(id)) {
            log.info("payment.webhook_duplicate webhook_id={} event={}", id, event);
            return;
        }

        switch (event) {
            case "charge.paid", "charge.expired", "charge.cancelled" -> {
                if (txid == null || payments.findByTxid(txid).isEmpty()) {
                    log.warn("payment.webhook_unknown_charge webhook_id={} txid={}", id, txid);
                    break;
                }

                try {
                    syncPayment.handle(txid);
                } catch (PixGatewayException exception) {
                    // Sem a fonte da verdade não decide nada: 503 e o PSP reenvia.
                    throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PSP indisponível para confirmar a cobrança.");
                }
            }
            case "pix.received" -> log.warn(
                "payment.pix_without_charge e2e_id={} — Pix recebido sem cobrança; conferir na conciliação diária",
                data.path("e2e_id").asString(data.path("pix").path("e2e_id").asString(""))
            );
            default -> log.info("payment.webhook_ignored webhook_id={} event={}", id, event);
        }

        transaction.executeWithoutResult(status -> payments.recordWebhookEvent(id, event.isEmpty() ? "unknown" : event, txid));
    }
}
