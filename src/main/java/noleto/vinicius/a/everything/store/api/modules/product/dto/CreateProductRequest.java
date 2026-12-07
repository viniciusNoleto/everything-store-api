package noleto.vinicius.a.everything.store.api.modules.product.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Produto novo com atributos e variantes. Os atributos ficam na ordem enviada e são fixos depois da
 * criação (podem só ganhar opções). Sem atributos → exatamente uma variante.
 */
public record CreateProductRequest(
    @NotBlank @Size(max = 255) String name,
    @Size(max = 5) List<@Valid AttributeRequest> attributes,
    @NotEmpty @Size(max = 500) List<@Valid NewVariantRequest> variants
) {
}
