package noleto.vinicius.a.everything.store.api.modules.cart.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItem;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItemId;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItemRepository;
import noleto.vinicius.a.everything.store.api.modules.cart.CartRules;
import noleto.vinicius.a.everything.store.api.modules.cart.dto.AddCartItemRequest;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Põe a variante no carrinho, somando à quantidade que já estava. 404 se a variante não existe. */
@Component
@RequiredArgsConstructor
public class AddCartItem {

    private final CartItemRepository cartItems;

    @Transactional
    public void handle(Long userId, AddCartItemRequest request) {
        ProductVariant variant = cartItems.findVariant(request.variantId())
            .orElseThrow(() -> ApiException.notFound("Variante não encontrada."));
        int quantity = request.quantity() == null ? 1 : request.quantity();

        CartItem item = cartItems.findById(new CartItemId(userId, variant.getId())).orElse(null);
        int total = (item == null ? 0 : item.getQuantity()) + quantity;

        CartRules.checkQuantity(variant, total);

        if (item == null) {
            cartItems.save(new CartItem(userId, variant, total));
        } else {
            item.setQuantity(total);
        }
    }
}
