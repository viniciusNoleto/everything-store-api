package noleto.vinicius.a.everything.store.api.modules.cart.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItem;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItemId;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItemRepository;
import noleto.vinicius.a.everything.store.api.modules.cart.CartRules;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Troca a quantidade de um item que já está no carrinho (404 se não está). */
@Component
@RequiredArgsConstructor
public class UpdateCartItem {

    private final CartItemRepository cartItems;

    @Transactional
    public void handle(Long userId, UUID variantId, int quantity) {
        CartItem item = cartItems.findById(new CartItemId(userId, variantId))
            .orElseThrow(() -> ApiException.notFound("Item não está no carrinho."));

        // Diminuir sempre pode (o cliente está ajustando a um estoque que caiu); aumentar passa pelas regras.
        if (quantity > item.getQuantity()) {
            CartRules.checkQuantity(item.getVariant(), quantity);
        }

        item.setQuantity(quantity);
    }
}
