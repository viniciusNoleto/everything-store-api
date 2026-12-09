package noleto.vinicius.a.everything.store.api.modules.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription.Highlight;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription.Section;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription.SpecificationGroup;

import java.util.List;
import java.util.UUID;

/**
 * Descrição inteira (o PUT substitui tudo). `variant_ids`: as variantes do produto que passam a usar esta descrição
 * (saem da que usavam antes). No PUT, ausente mantém as atuais e a lista substitui: quem saiu fica sem descrição.
 */
public record ProductDescriptionRequest(
    @NotBlank @Size(max = 255) String title,
    @Size(max = 10) List<@NotNull @Valid Highlight> highlights,
    @Size(max = 20) List<@NotNull @Valid Section> sections,
    @Size(max = 20) List<@NotNull @Valid SpecificationGroup> specifications,
    @Size(max = 50) List<@NotBlank @Size(max = 255) String> packageContents,
    @Size(max = 500) String warranty,
    @Min(1) Integer weightGrams,
    @Size(max = 500) List<@NotNull UUID> variantIds
) {
}
