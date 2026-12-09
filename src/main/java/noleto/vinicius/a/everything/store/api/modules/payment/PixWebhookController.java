package noleto.vinicius.a.everything.store.api.modules.payment;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.HandlePixWebhook;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Webhook do PSP Pix (cadastrado no gateway como `.../api/payments/pix/webhook`). Sem sessão: a autenticação é a
 * assinatura. O corpo chega cru (bytes) porque a assinatura é do texto exato. Qualquer 2xx conta como entregue.
 */
@RestController
@RequiredArgsConstructor
public class PixWebhookController {

    private final HandlePixWebhook handlePixWebhook;

    @PostMapping(value = "/api/payments/pix/webhook", consumes = "*/*")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void receive(
        @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
        @RequestHeader(value = "X-Webhook-Token", required = false) String token,
        @RequestHeader(value = "X-Webhook-Id", required = false) String webhookId,
        @RequestBody byte[] body
    ) {
        handlePixWebhook.handle(new HandlePixWebhook.Headers(signature, token, webhookId), body);
    }
}
