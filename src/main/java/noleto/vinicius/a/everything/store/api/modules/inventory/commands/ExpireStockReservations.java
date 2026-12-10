package noleto.vinicius.a.everything.store.api.modules.inventory.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.inventory.InventoryProperties;
import noleto.vinicius.a.everything.store.api.modules.inventory.StockReservationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Marca como `expired` as reservas cujo prazo passou. O disponível já ignora a reserva vencida (as unidades voltam a
 * ser vendidas na hora); a varredura só deixa o status fiel e o índice das ativas pequeno. O pedido segue o PSP.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExpireStockReservations {

    private static final int BATCH_SIZE = 500;

    private final StockReservationRepository reservations;
    private final InventoryProperties properties;
    private final TransactionTemplate transaction;

    @Scheduled(fixedDelayString = "${app.inventory.expire-interval-ms:30000}", initialDelayString = "${app.inventory.expire-interval-ms:30000}")
    public void scheduled() {
        if (properties.expireEnabled()) {
            handle();
        }
    }

    /** Devolve quantas reservas marcou. */
    public int handle() {
        Integer expired = transaction.execute(status -> reservations.expireOverdue(BATCH_SIZE));

        if (expired != null && expired > 0) {
            log.info("stock.reservations_expired count={}", expired);
        }

        return expired == null ? 0 : expired;
    }
}
