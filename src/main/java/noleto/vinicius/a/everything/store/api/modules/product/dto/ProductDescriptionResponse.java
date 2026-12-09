package noleto.vinicius.a.everything.store.api.modules.product.dto;

import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription.Highlight;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription.Section;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription.SpecificationGroup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;

import java.util.List;
import java.util.UUID;

/** `variant_ids`: as variantes que usam a descrição, na ordem do produto. */
public record ProductDescriptionResponse(
    UUID id,
    String title,
    List<Highlight> highlights,
    List<Section> sections,
    List<SpecificationGroup> specifications,
    List<String> packageContents,
    String warranty,
    Integer weightGrams,
    List<UUID> variantIds
) {

    public static ProductDescriptionResponse from(ProductDescription description, Product product) {
        return new ProductDescriptionResponse(
            description.getId(),
            description.getTitle(),
            description.getHighlights(),
            description.getSections(),
            description.getSpecifications(),
            description.getPackageContents(),
            description.getWarranty(),
            description.getWeightGrams(),
            product.getVariants().stream()
                .filter(variant -> description.getId().equals(variant.getDescriptionId()))
                .map(ProductVariant::getId)
                .toList()
        );
    }
}
