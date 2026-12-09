package noleto.vinicius.a.everything.store.api.modules.cart.commands;

import noleto.vinicius.a.everything.store.api.modules.cart.CartItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Tira a variante do carrinho (idempotente). */
@Component
@RequiredArgsConstructor
public class RemoveCartItem {

    private final CartItemRepository cartItems;

    @Transactional
    public void handle(Long userId, UUID variantId) {
        cartItems.remove(userId, variantId);
    }
}
