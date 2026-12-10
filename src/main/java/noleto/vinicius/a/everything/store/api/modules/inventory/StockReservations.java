package noleto.vinicius.a.everything.store.api.modules.inventory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Estoque com reserva (stock reservation). `product_variants.stock` é o físico; o disponível para venda é o físico
 * menos as reservas ativas no prazo. O checkout reserva, o pagamento confirmado baixa do físico, o cancelamento
 * libera e o prazo vencido devolve as unidades sozinho. Tudo na transação de quem chama, com as variantes travadas.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockReservations {

    private final StockReservationRepository reservations;
    private final InventoryProperties properties;

    /**
     * Trava as variantes (até o commit de quem chama) e lê o estoque delas; a que não existe fica de fora do mapa.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<UUID, VariantStock> lock(Collection<UUID> variantIds) {
        if (variantIds.isEmpty()) {
            return Map.of();
        }

        // Dois comandos de propósito: no READ COMMITTED, um SELECT ... FOR UPDATE que esperou a trava segue com a foto
        // de quando começou e não veria a reserva gravada por quem a segurava. A leitura depois da trava vê tudo.
        reservations.lockVariants(variantIds);

        Map<UUID, VariantStock> stock = new HashMap<>();

        for (Object[] row : reservations.findStock(variantIds)) {
            UUID variantId = (UUID) row[0];
            stock.put(variantId, new VariantStock(variantId, ((Number) row[1]).intValue(), ((Number) row[2]).intValue()));
        }

        return stock;
    }

    /** Separa as unidades do pedido. Quem chama já travou as variantes com {@link #lock} e conferiu o disponível. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(UUID orderId, Map<UUID, Integer> quantities, Instant paymentExpiresAt) {
        Instant expiresAt = expiresAfter(paymentExpiresAt);

        quantities.forEach((variantId, quantity) ->
            reservations.save(new StockReservation(orderId, variantId, quantity, expiresAt)));
    }

    /**
     * Pagamento confirmado: baixa do físico as unidades do pedido, tudo ou nada. A reserva ativa no prazo já garante
     * as unidades; a vencida (ou liberada) só baixa se o disponível de agora ainda cobre. Sem estoque devolve false e
     * não muda nada. Idempotente: o que já foi baixado fica como está.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean commit(UUID orderId) {
        List<UUID> variantIds = reservations.findVariantIdsByOrder(orderId);

        if (variantIds.isEmpty()) {
            return true;
        }

        Map<UUID, VariantStock> stock = lock(variantIds);
        List<StockReservation> orderReservations = reservations.lockByOrder(orderId);
        Set<UUID> held = new HashSet<>(reservations.findHeldIdsByOrder(orderId));

        Map<UUID, Integer> free = new HashMap<>();
        stock.forEach((variantId, variantStock) -> free.put(variantId, variantStock.available()));

        List<StockReservation> pending = new ArrayList<>();

        for (StockReservation reservation : orderReservations) {
            if (reservation.getStatus() == StockReservationStatus.COMMITTED) {
                continue;
            }

            if (!held.contains(reservation.getId())) {
                int left = free.getOrDefault(reservation.getVariantId(), 0) - reservation.getQuantity();

                if (left < 0) {
                    log.warn("stock.commit_without_stock order={} variant={} quantity={}", orderId, reservation.getVariantId(), reservation.getQuantity());
                    return false;
                }

                free.put(reservation.getVariantId(), left);
            }

            pending.add(reservation);
        }

        for (StockReservation reservation : pending) {
            reservations.takeFromStock(reservation.getVariantId(), reservation.getQuantity());
            reservation.commit();
        }

        return true;
    }

    /** Pedido encerrado sem pagamento: as reservas ativas viram `released` (cancelado) ou `expired`. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(UUID orderId, StockReservationStatus status) {
        if (status != StockReservationStatus.RELEASED && status != StockReservationStatus.EXPIRED) {
            throw new IllegalArgumentException("Status de liberação inválido: " + status);
        }

        reservations.closeActiveByOrder(orderId, status.slug());
    }

    /** O PSP deu ao Pix um prazo maior que o nosso (cobrança criada depois): a reserva acompanha enquanto vale. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void extend(UUID orderId, Instant paymentExpiresAt) {
        reservations.extendByOrder(orderId, expiresAfter(paymentExpiresAt));
    }

    private Instant expiresAfter(Instant paymentExpiresAt) {
        return paymentExpiresAt.plusSeconds(properties.reservationGraceSeconds());
    }
}
