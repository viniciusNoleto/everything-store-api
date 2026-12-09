package noleto.vinicius.a.everything.store.api.modules.payment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Autenticidade do webhook do PSP, nos dois modos dele:
 * <ul>
 *   <li>`hmac`: `X-Webhook-Signature: t=<unix>,v1=<hex>`, com `v1` = HMAC-SHA256 de `"<t>.<corpo cru>"` pelo segredo.
 *       O `t` assinado precisa estar a até `toleranceSeconds` do nosso relógio (webhook capturado não serve depois);</li>
 *   <li>`token`: `X-Webhook-Token` igual ao segredo.</li>
 * </ul>
 * As comparações têm tempo constante.
 */
public final class WebhookSignature {

    private WebhookSignature() {
    }

    public static boolean isValid(String signatureHeader, String tokenHeader, byte[] body, String secret, long nowEpochSeconds, int toleranceSeconds) {
        if (secret == null || secret.isBlank()) {
            return false;
        }

        if (signatureHeader != null && !signatureHeader.isBlank()) {
            return isValidHmac(signatureHeader, body, secret, nowEpochSeconds, toleranceSeconds);
        }

        return tokenHeader != null && constantTimeEquals(tokenHeader, secret);
    }

    /** O header como o PSP manda, para os testes e a documentação. */
    public static String sign(byte[] body, String secret, long epochSeconds) {
        return "t=" + epochSeconds + ",v1=" + hmac(secret, epochSeconds, body);
    }

    private static boolean isValidHmac(String header, byte[] body, String secret, long now, int tolerance) {
        Map<String, String> parts = new HashMap<>();

        for (String part : header.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2) {
                parts.putIfAbsent(pair[0], pair[1]);
            }
        }

        long timestamp;
        try {
            timestamp = Long.parseLong(parts.getOrDefault("t", ""));
        } catch (NumberFormatException exception) {
            return false;
        }

        if (Math.abs(now - timestamp) > tolerance) {
            return false;
        }

        return constantTimeEquals(hmac(secret, timestamp, body), parts.getOrDefault("v1", ""));
    }

    private static String hmac(String secret, long timestamp, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
