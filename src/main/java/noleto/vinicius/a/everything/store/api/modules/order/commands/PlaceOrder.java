package noleto.vinicius.a.everything.store.api.modules.order.commands;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.common.exception.ValidationException;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItem;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItemRepository;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentMethod;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentProperties;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.PickupPoint;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.PickupPointRepository;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.queries.ListFulfillmentOptions;
import noleto.vinicius.a.everything.store.api.modules.order.Order;
import noleto.vinicius.a.everything.store.api.modules.order.OrderItem;
import noleto.vinicius.a.everything.store.api.modules.order.OrderRepository;
import noleto.vinicius.a.everything.store.api.modules.order.dto.PlaceOrderRequest;
import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import noleto.vinicius.a.everything.store.api.modules.payment.PixProperties;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.VariantDescription;
import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Transforma o carrinho em pedido, numa transação: confere a entrega, trava as variantes e confere o estoque de cada
 * item (409 se algum não tem mais), reserva o estoque, copia os itens, cria o pagamento `creating` e esvazia o
 * carrinho. A cobrança no PSP é criada depois do commit ({@code Checkout}), sem segurar o banco esperando a rede.
 */
@Component
@RequiredArgsConstructor
public class PlaceOrder {

    private final CartItemRepository cartItems;
    private final OrderRepository orders;
    private final PickupPointRepository pickupPoints;
    private final UserRepository users;
    private final FulfillmentProperties fulfillmentProperties;
    private final PixProperties pixProperties;

    @Transactional
    public UUID handle(Long userId, PlaceOrderRequest request) {
        FulfillmentMethod method = FulfillmentMethod.fromSlug(request.fulfillmentMethod())
            .orElseThrow(() -> ValidationException.field("fulfillment_method", "forma de entrega inválida"));

        PickupPoint pickupPoint = null;

        if (method == FulfillmentMethod.DELIVERY && !fulfillmentProperties.deliveryEnabled()) {
            throw ApiException.unprocessable(ListFulfillmentOptions.DELIVERY_UNAVAILABLE);
        }

        if (method == FulfillmentMethod.PICKUP) {
            if (request.pickupPointId() == null) {
                throw ValidationException.field("pickup_point_id", "escolha a loja de retirada");
            }

            pickupPoint = pickupPoints.findActiveById(request.pickupPointId())
                .orElseThrow(() -> ValidationException.field("pickup_point_id", "loja de retirada indisponível"));
        }

        User user = users.findById(userId).orElseThrow(ApiException::unauthorized);

        // Trava antes de carregar o carrinho: assim as variantes do carrinho já vêm com o estoque travado.
        List<UUID> variantIds = cartItems.findVariantIds(userId);

        if (variantIds.isEmpty()) {
            throw ApiException.unprocessable("Seu carrinho está vazio.");
        }

        orders.lockVariants(variantIds);
        List<CartItem> items = cartItems.findByUser(userId);

        List<String> missing = items.stream()
            .filter(item -> item.getVariant().getStock() < item.getQuantity())
            .map(item -> describe(item.getVariant()))
            .toList();

        if (!missing.isEmpty()) {
            throw ApiException.conflict("Sem estoque suficiente para: " + String.join("; ", missing) + ". Ajuste o carrinho e tente de novo.");
        }

        Order order = new Order(userId, method, pickupPoint, BigDecimal.ZERO);

        for (CartItem item : items) {
            ProductVariant variant = item.getVariant();

            order.addItem(new OrderItem(
                variant.getProduct().getId(),
                variant.getId(),
                variant.getProduct().getName(),
                VariantDescription.label(variant),
                VariantDescription.imageUrl(variant),
                variant.getPrice(),
                item.getQuantity()
            ));

            variant.setStock(variant.getStock() - item.getQuantity());
        }

        long amountCents = order.getTotal().movePointRight(2).longValueExact();

        if (amountCents <= 0) {
            throw ApiException.unprocessable("O pedido precisa ter valor para ser pago com Pix.");
        }

        orders.save(order);

        order.attachPayment(new Payment(
            order,
            amountCents,
            pixProperties.chargeExpiresInSeconds(),
            user.getName().length() > 200 ? user.getName().substring(0, 200) : user.getName(),
            user.getDocument(),
            Instant.now()
        ));

        cartItems.clear(userId);

        return order.getId();
    }

    private static String describe(ProductVariant variant) {
        String label = VariantDescription.label(variant);
        return label.isEmpty() ? variant.getProduct().getName() : variant.getProduct().getName() + " (" + label + ")";
    }
}
