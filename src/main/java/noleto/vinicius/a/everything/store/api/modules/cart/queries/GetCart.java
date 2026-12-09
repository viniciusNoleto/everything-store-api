package noleto.vinicius.a.everything.store.api.modules.cart.queries;

import noleto.vinicius.a.everything.store.api.modules.cart.CartItemRepository;
import noleto.vinicius.a.everything.store.api.modules.cart.dto.CartItemResponse;
import noleto.vinicius.a.everything.store.api.modules.cart.dto.CartResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** O carrinho do usuário, com preço e estoque de agora. */
@Component
@RequiredArgsConstructor
public class GetCart {

    private final CartItemRepository cartItems;

    @Transactional(readOnly = true)
    public CartResponse handle(Long userId) {
        return CartResponse.of(cartItems.findByUser(userId).stream().map(CartItemResponse::from).toList());
    }
}
