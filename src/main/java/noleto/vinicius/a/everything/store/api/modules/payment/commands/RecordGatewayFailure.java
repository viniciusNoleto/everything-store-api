package noleto.vinicius.a.everything.store.api.modules.payment.commands;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Anota no pagamento que a última conversa com o PSP falhou (a conciliação tenta de novo mais tarde). */
@Component
@RequiredArgsConstructor
public class RecordGatewayFailure {

    private final PaymentRepository payments;

    @Transactional
    public void handle(String txid, String error) {
        payments.lockByTxid(txid).ifPresent(payment -> payment.synced(Instant.now(), error));
    }
}
