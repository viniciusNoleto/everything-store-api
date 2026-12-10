package noleto.vinicius.a.everything.store.api.modules.inventory;

import java.util.UUID;

/** Estoque de uma variante lido com a linha travada: físico e quanto dele as reservas ativas no prazo separam. */
public record VariantStock(UUID variantId, int onHand, int reserved) {

    public int available() {
        return Math.max(onHand - reserved, 0);
    }
}
