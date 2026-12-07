package noleto.vinicius.a.everything.store.api.modules.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Variante enviada junto com o produto novo. Como ainda não há IDs, `attributes` usa o nome do atributo e
 * o rótulo da opção (ex.: {"Cor": "Azul", "Tamanho": "M"}); vazio/ausente em produto sem atributos.
 */
public record NewVariantRequest(
    @NotBlank @Size(max = 64) String sku,
    Map<String, String> attributes,
    @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
    @NotNull @Min(0) Integer stock
) {
}
