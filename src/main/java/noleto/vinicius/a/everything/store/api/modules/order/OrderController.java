package noleto.vinicius.a.everything.store.api.modules.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.common.security.AuthUser;
import noleto.vinicius.a.everything.store.api.common.security.Authenticated;
import noleto.vinicius.a.everything.store.api.common.security.CurrentUser;
import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.order.commands.CancelOrder;
import noleto.vinicius.a.everything.store.api.modules.order.commands.Checkout;
import noleto.vinicius.a.everything.store.api.modules.order.commands.RetryOrderPayment;
import noleto.vinicius.a.everything.store.api.modules.order.dto.OrderResponse;
import noleto.vinicius.a.everything.store.api.modules.order.dto.OrderSummaryResponse;
import noleto.vinicius.a.everything.store.api.modules.order.dto.PlaceOrderRequest;
import noleto.vinicius.a.everything.store.api.modules.order.queries.GetOrder;
import noleto.vinicius.a.everything.store.api.modules.order.queries.ListOrders;
import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.SyncPayment;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Pedidos do cliente logado. Ler um pedido que espera o Pix também concilia com o PSP (no máximo a cada
 * `sync-after-seconds`): a tela que acompanha o pagamento vê a confirmação mesmo sem o webhook.
 */
@Authenticated
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final ListOrders listOrders;
    private final GetOrder getOrder;
    private final Checkout checkout;
    private final CancelOrder cancelOrder;
    private final RetryOrderPayment retryOrderPayment;
    private final SyncPayment syncPayment;

    @GetMapping
    public PageResponse<OrderSummaryResponse> index(
        @CurrentUser AuthUser user,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int size
    ) {
        return listOrders.handle(user.id(), page, size);
    }

    @GetMapping("/{orderId}")
    public OrderResponse show(@CurrentUser AuthUser user, @PathVariable UUID orderId) {
        OrderResponse order = getOrder.handle(user.id(), orderId);

        if (order.payment() == null || !order.status().equals(OrderStatus.AWAITING_PAYMENT)) {
            return order;
        }

        syncPayment.ifStale(Payment.txidOf(orderId));
        return getOrder.handle(user.id(), orderId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse store(@CurrentUser AuthUser user, @Valid @RequestBody PlaceOrderRequest request) {
        return checkout.handle(user.id(), request);
    }

    @PostMapping("/{orderId}/payment")
    public OrderResponse retryPayment(@CurrentUser AuthUser user, @PathVariable UUID orderId) {
        retryOrderPayment.handle(user.id(), orderId);
        return getOrder.handle(user.id(), orderId);
    }

    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancel(@CurrentUser AuthUser user, @PathVariable UUID orderId) {
        cancelOrder.handle(user.id(), orderId);
        return getOrder.handle(user.id(), orderId);
    }
}
