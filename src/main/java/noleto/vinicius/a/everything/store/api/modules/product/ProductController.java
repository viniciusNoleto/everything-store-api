package noleto.vinicius.a.everything.store.api.modules.product;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.common.security.AdminOnly;
import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.product.commands.AddAttributeOption;
import noleto.vinicius.a.everything.store.api.modules.product.commands.AddProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.commands.CreateProduct;
import noleto.vinicius.a.everything.store.api.modules.product.commands.CreateProductDescription;
import noleto.vinicius.a.everything.store.api.modules.product.commands.DeleteProduct;
import noleto.vinicius.a.everything.store.api.modules.product.commands.DeleteProductDescription;
import noleto.vinicius.a.everything.store.api.modules.product.commands.DeleteProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.commands.UpdateProduct;
import noleto.vinicius.a.everything.store.api.modules.product.commands.UpdateProductDescription;
import noleto.vinicius.a.everything.store.api.modules.product.commands.UpdateProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.dto.CreateProductRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.OptionRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.OptionResponse;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductDescriptionRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductDescriptionResponse;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductResponse;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse;
import noleto.vinicius.a.everything.store.api.modules.product.dto.UpdateProductRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantResponse;
import noleto.vinicius.a.everything.store.api.modules.product.queries.GetProductById;
import noleto.vinicius.a.everything.store.api.modules.product.queries.GetProductDescription;
import noleto.vinicius.a.everything.store.api.modules.product.queries.ListProducts;

/**
 * Catálogo: leitura pública; criar, editar e excluir produtos, opções e variantes é só de admin.
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ListProducts listProducts;
    private final GetProductById getProductById;
    private final CreateProduct createProduct;
    private final UpdateProduct updateProduct;
    private final DeleteProduct deleteProduct;
    private final AddAttributeOption addAttributeOption;
    private final AddProductVariant addProductVariant;
    private final UpdateProductVariant updateProductVariant;
    private final DeleteProductVariant deleteProductVariant;
    private final GetProductDescription getProductDescription;
    private final CreateProductDescription createProductDescription;
    private final UpdateProductDescription updateProductDescription;
    private final DeleteProductDescription deleteProductDescription;

    @GetMapping
    public PageResponse<ProductSummaryResponse> index(
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return listProducts.handle(search, page, size);
    }

    @GetMapping("/{productId}")
    public ProductResponse show(@PathVariable UUID productId) {
        return getProductById.handle(productId);
    }

    @AdminOnly
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse store(@Valid @RequestBody CreateProductRequest request) {
        return createProduct.handle(request);
    }

    @AdminOnly
    @PutMapping("/{productId}")
    public ProductResponse update(@PathVariable UUID productId, @Valid @RequestBody UpdateProductRequest request) {
        return updateProduct.handle(productId, request);
    }

    @AdminOnly
    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void destroy(@PathVariable UUID productId) {
        deleteProduct.handle(productId);
    }

    @AdminOnly
    @PostMapping("/{productId}/attributes/{attributeId}/options")
    @ResponseStatus(HttpStatus.CREATED)
    public OptionResponse storeOption(
        @PathVariable UUID productId,
        @PathVariable UUID attributeId,
        @Valid @RequestBody OptionRequest request
    ) {
        return addAttributeOption.handle(productId, attributeId, request);
    }

    @AdminOnly
    @PostMapping("/{productId}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    public VariantResponse storeVariant(@PathVariable UUID productId, @Valid @RequestBody VariantRequest request) {
        return addProductVariant.handle(productId, request);
    }

    @AdminOnly
    @PutMapping("/{productId}/variants/{variantId}")
    public VariantResponse updateVariant(
        @PathVariable UUID productId,
        @PathVariable UUID variantId,
        @Valid @RequestBody VariantRequest request
    ) {
        return updateProductVariant.handle(productId, variantId, request);
    }

    @AdminOnly
    @DeleteMapping("/{productId}/variants/{variantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void destroyVariant(@PathVariable UUID productId, @PathVariable UUID variantId) {
        deleteProductVariant.handle(productId, variantId);
    }

    @GetMapping("/{productId}/descriptions/{descriptionId}")
    public ProductDescriptionResponse showDescription(@PathVariable UUID productId, @PathVariable UUID descriptionId) {
        return getProductDescription.handle(productId, descriptionId);
    }

    @AdminOnly
    @PostMapping("/{productId}/descriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDescriptionResponse storeDescription(
        @PathVariable UUID productId,
        @Valid @RequestBody ProductDescriptionRequest request
    ) {
        return createProductDescription.handle(productId, request);
    }

    @AdminOnly
    @PutMapping("/{productId}/descriptions/{descriptionId}")
    public ProductDescriptionResponse updateDescription(
        @PathVariable UUID productId,
        @PathVariable UUID descriptionId,
        @Valid @RequestBody ProductDescriptionRequest request
    ) {
        return updateProductDescription.handle(productId, descriptionId, request);
    }

    @AdminOnly
    @DeleteMapping("/{productId}/descriptions/{descriptionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void destroyDescription(@PathVariable UUID productId, @PathVariable UUID descriptionId) {
        deleteProductDescription.handle(productId, descriptionId);
    }
}
