package noleto.vinicius.a.everything.store.api.modules.payment.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.PixProperties;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGatewayException;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Conciliação agendada: passa pelas cobranças em aberto que ninguém consultou há um tempo e pergunta ao PSP. É ela que
 * acha o pagamento cujo webhook se perdeu (ou esgotou as retentativas), a cobrança que expirou sem aviso e a criação
 * que falhou com o PSP fora do ar.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReconcilePayments {

    private static final int BATCH_SIZE = 50;
    private static final List<PaymentStatus> OPEN = List.of(PaymentStatus.CREATING, PaymentStatus.PENDING);

    private final PaymentRepository payments;
    private final SyncPayment syncPayment;
    private final PixProperties properties;

    @Scheduled(fixedDelayString = "${app.pix.reconcile-interval-ms:30000}", initialDelayString = "${app.pix.reconcile-interval-ms:30000}")
    public void scheduled() {
        if (properties.reconcileEnabled()) {
            handle();
        }
    }

    /** Devolve quantas cobranças consultou. */
    public int handle() {
        Instant before = Instant.now().minusSeconds(properties.syncAfterSeconds());
        List<String> txids = payments.findTxidsSyncedBefore(OPEN, before, PageRequest.of(0, BATCH_SIZE));
        int failures = 0;

        for (String txid : txids) {
            try {
                syncPayment.handle(txid);
            } catch (PixGatewayException exception) {
                failures++;
            } catch (RuntimeException exception) {
                failures++;
                log.error("payment.reconcile_error txid={}", txid, exception);
            }
        }

        if (!txids.isEmpty()) {
            log.info("payment.reconcile checked={} failures={}", txids.size(), failures);
        }

        return txids.size();
    }
}
