package noleto.vinicius.a.everything.store.api.modules.cart;

import noleto.vinicius.a.everything.store.api.common.security.AuthUser;
import noleto.vinicius.a.everything.store.api.common.security.Authenticated;
import noleto.vinicius.a.everything.store.api.common.security.CurrentUser;
import noleto.vinicius.a.everything.store.api.modules.cart.commands.AddCartItem;
import noleto.vinicius.a.everything.store.api.modules.cart.commands.RemoveCartItem;
import noleto.vinicius.a.everything.store.api.modules.cart.commands.UpdateCartItem;
import noleto.vinicius.a.everything.store.api.modules.cart.dto.AddCartItemRequest;
import noleto.vinicius.a.everything.store.api.modules.cart.dto.CartResponse;
import noleto.vinicius.a.everything.store.api.modules.cart.dto.UpdateCartItemRequest;
import noleto.vinicius.a.everything.store.api.modules.cart.queries.GetCart;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Carrinho do usuário logado. Toda mudança responde o carrinho inteiro, já atualizado. */
@Authenticated
@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final GetCart getCart;
    private final AddCartItem addCartItem;
    private final UpdateCartItem updateCartItem;
    private final RemoveCartItem removeCartItem;

    @GetMapping
    public CartResponse show(@CurrentUser AuthUser user) {
        return getCart.handle(user.id());
    }

    @PostMapping("/items")
    public CartResponse store(@CurrentUser AuthUser user, @Valid @RequestBody AddCartItemRequest request) {
        addCartItem.handle(user.id(), request);
        return getCart.handle(user.id());
    }

    @PutMapping("/items/{variantId}")
    public CartResponse update(@CurrentUser AuthUser user, @PathVariable UUID variantId, @Valid @RequestBody UpdateCartItemRequest request) {
        updateCartItem.handle(user.id(), variantId, request.quantity());
        return getCart.handle(user.id());
    }

    @DeleteMapping("/items/{variantId}")
    public CartResponse destroy(@CurrentUser AuthUser user, @PathVariable UUID variantId) {
        removeCartItem.handle(user.id(), variantId);
        return getCart.handle(user.id());
    }
}
