package noleto.vinicius.a.everything.store.api.modules.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Variante a criar ou substituir num produto existente. `attributes` no mesmo formato da resposta:
 * ID do atributo → ID da opção, um para cada atributo do produto; vazio/ausente em produto sem atributos.
 */
public record VariantRequest(
    @NotBlank @Size(max = 64) String sku,
    Map<UUID, UUID> attributes,
    @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
    @NotNull @Min(0) Integer stock
) {
}
