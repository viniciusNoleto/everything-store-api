package noleto.vinicius.a.everything.store.api.modules.inventory;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Reservas de estoque do checkout.
 *
 * @param reservationGraceSeconds folga da reserva depois do vencimento do Pix, para o veredito do PSP chegar
 * @param expireEnabled           liga a varredura agendada que marca as reservas vencidas como `expired`
 * @param expireIntervalMs        intervalo entre as rodadas da varredura
 */
@ConfigurationProperties("app.inventory")
public record InventoryProperties(
    @DefaultValue("60") int reservationGraceSeconds,
    @DefaultValue("true") boolean expireEnabled,
    @DefaultValue("30000") long expireIntervalMs
) {
}
