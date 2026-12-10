package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.inventory.StockReservations;
import noleto.vinicius.a.everything.store.api.modules.inventory.VariantStock;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.VariantAttributes;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Substitui opções escolhidas, preço e estoque de uma variante; e a galeria, quando `images` vem. `stock` é o
 * disponível para venda, como na leitura: o físico fica esse valor mais o que os checkouts em aberto reservaram.
 */
@Component
@RequiredArgsConstructor
public class UpdateProductVariant {

    private final ProductRepository products;
    private final StockReservations stockReservations;

    @Transactional
    public VariantResponse handle(UUID productId, UUID variantId, VariantRequest request) {
        // Trava antes de carregar: a variante vem com o físico de depois da trava, e nenhuma reserva entra no meio.
        VariantStock stock = stockReservations.lock(List.of(variantId)).get(variantId);

        Product product = ProductLookup.product(products, productId);
        ProductVariant variant = ProductLookup.variant(product, variantId);

        Map<UUID, UUID> chosen = VariantAttributes.validateIds(product.getAttributes(), request.attributes());


        if (product.hasVariantWith(chosen, variantId)) {
            throw ApiException.conflict("O produto já tem uma variante com essa combinação de opções.");
        }

        variant.replaceAttributes(chosen);
        variant.setPrice(request.price());
        variant.changeAvailableStock(request.stock(), stock == null ? 0 : stock.reserved());

        if (request.images() != null) {
            variant.replaceImages(request.images());
        }

        products.flush();

        return VariantResponse.from(variant);
    }
}
