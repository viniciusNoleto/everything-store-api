package noleto.vinicius.a.everything.store.api.modules.payment.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.order.OrderStatus;
import noleto.vinicius.a.everything.store.api.modules.order.OrderStock;
import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.PixProperties;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.GatewayCharge;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGateway;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGatewayException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Concilia um pagamento em aberto com o PSP: consulta a cobrança (`GET /api/charges/:txid`) e aplica o status. Cobre
 * o webhook perdido, atrasado ou que nunca chegou. Para um pagamento `creating` (a criação falhou ou a resposta se
 * perdeu): se a cobrança existe, aplica; se não existe, tenta criar de novo enquanto o prazo não venceu e, depois dele,
 * encerra o pedido (com o estoque de volta).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncPayment {

    /** Folga depois do vencimento antes de desistir de uma cobrança que nunca apareceu no PSP. */
    private static final Duration GIVE_UP_GRACE = Duration.ofMinutes(1);

    private final PaymentRepository payments;
    private final PixGateway gateway;
    private final ApplyChargeStatus applyChargeStatus;
    private final CreatePixCharge createPixCharge;
    private final RecordGatewayFailure recordGatewayFailure;
    private final OrderStock orderStock;
    private final PixProperties properties;
    private final TransactionTemplate transaction;

    /** Só consulta se a última consulta tem mais de `sync-after-seconds` (a tela do pedido chama a cada poucos segundos). */
    public void ifStale(String txid) {
        payments.findByTxid(txid)
            .filter(Payment::isOpen)
            .filter(payment -> payment.getLastSyncedAt() == null
                || payment.getLastSyncedAt().isBefore(Instant.now().minusSeconds(properties.syncAfterSeconds())))
            .ifPresent(payment -> {
                try {
                    handle(payment.getTxid());
                } catch (PixGatewayException exception) {
                    // A tela segue com o que temos; a conciliação tenta de novo.
                    log.debug("payment.sync_skipped txid={} error={}", txid, exception.summary());
                }
            });
    }

    /** Lança {@link PixGatewayException} se o PSP não respondeu (o erro fica anotado no pagamento). */
    public void handle(String txid) {
        Payment payment = payments.findByTxid(txid).orElse(null);

        if (payment == null || !payment.isOpen()) {
            return;
        }

        Optional<GatewayCharge> charge;

        try {
            charge = gateway.findCharge(txid);
        } catch (PixGatewayException exception) {
            recordGatewayFailure.handle(txid, exception.summary());
            throw exception;
        }

        if (charge.isPresent()) {
            applyChargeStatus.handle(charge.get());
            return;
        }

        if (payment.getStatus() == PaymentStatus.PENDING) {
            // O PSP não conhece uma cobrança que ele mesmo confirmou: não mexe no pedido, só registra.
            log.error("payment.charge_missing txid={}", txid);
            recordGatewayFailure.handle(txid, "charge_missing");
            return;
        }

        if (Instant.now().isAfter(payment.getExpiresAt().plus(GIVE_UP_GRACE))) {
            giveUp(txid);
            return;
        }

        createPixCharge.handle(payment);
    }

    /** A cobrança nunca foi criada e o prazo do Pix já passou: o pedido expira e o estoque volta. */
    private void giveUp(String txid) {
        transaction.executeWithoutResult(status -> payments.lockByTxid(txid)
            .filter(payment -> payment.getStatus() == PaymentStatus.CREATING)
            .ifPresent(payment -> {
                payment.close(PaymentStatus.EXPIRED);
                payment.synced(Instant.now(), "charge_never_created");
                orderStock.closeAndRestock(payment.getOrder(), OrderStatus.EXPIRED, Instant.now());
                log.warn("payment.given_up txid={}", txid);
            }));
    }
}
