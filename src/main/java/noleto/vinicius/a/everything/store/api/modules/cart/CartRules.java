package noleto.vinicius.a.everything.store.api.modules.cart;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;

/** Quantidade que cabe no carrinho: pelo menos 1, até o estoque da variante e até {@link CartItem#MAX_QUANTITY}. */
public final class CartRules {

    private CartRules() {
    }

    public static void checkQuantity(ProductVariant variant, int quantity) {
        if (variant.getAvailableStock() <= 0) {
            throw ApiException.unprocessable("Esta opção está esgotada.");
        }

        if (quantity > CartItem.MAX_QUANTITY) {
            throw ApiException.unprocessable("Limite de " + CartItem.MAX_QUANTITY + " unidades por item.");
        }

        if (quantity > variant.getAvailableStock()) {
            throw ApiException.unprocessable(variant.getAvailableStock() == 1
                ? "Só há 1 unidade disponível desta opção."
                : "Só há " + variant.getAvailableStock() + " unidades disponíveis desta opção.");
        }
    }
}
