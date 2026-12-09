package noleto.vinicius.a.everything.store.api.modules.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Variante a criar ou substituir num produto existente. `attributes` no mesmo formato da resposta:
 * ID do atributo → ID da opção, um para cada atributo do produto; vazio/ausente em produto sem atributos.
 * `images`: URLs da galeria na ordem de exibição (a primeira é a capa). Na edição, ausente mantém as atuais e
 * `[]` remove todas.
 */
public record VariantRequest(
    Map<UUID, UUID> attributes,
    @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
    @NotNull @Min(0) Integer stock,
    @Size(max = 20) List<@NotBlank @Size(max = 2048) @Pattern(regexp = "^https?://\\S+$", message = "deve ser uma URL http(s)") String> images
) {
}
