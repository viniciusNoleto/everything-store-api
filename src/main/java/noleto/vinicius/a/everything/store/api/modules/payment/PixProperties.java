package noleto.vinicius.a.everything.store.api.modules.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Integração com o PSP Pix (mocked-payment-gateway).
 *
 * @param baseUrl                 endereço da API do PSP
 * @param apiKey                  `Authorization: Bearer` das rotas de integração
 * @param webhookSecret           segredo do webhook: HMAC (`X-Webhook-Signature`) ou token (`X-Webhook-Token`)
 * @param chargeExpiresInSeconds  validade do Pix (o estoque fica reservado esse tempo)
 * @param timeoutMs               conexão e leitura de cada chamada ao PSP
 * @param webhookToleranceSeconds diferença máxima entre o `t` da assinatura e o nosso relógio (contra replay)
 * @param reconcileEnabled        liga a conciliação agendada (webhook perdido, PSP que voltou do ar)
 * @param reconcileIntervalMs     intervalo entre as rodadas da conciliação
 * @param syncAfterSeconds        idade mínima da última consulta para consultar o PSP de novo (conciliação e tela)
 */
@ConfigurationProperties("app.pix")
public record PixProperties(
    String baseUrl,
    String apiKey,
    String webhookSecret,
    @DefaultValue("900") int chargeExpiresInSeconds,
    @DefaultValue("5000") int timeoutMs,
    @DefaultValue("300") int webhookToleranceSeconds,
    @DefaultValue("true") boolean reconcileEnabled,
    @DefaultValue("30000") long reconcileIntervalMs,
    @DefaultValue("10") int syncAfterSeconds
) {
}
