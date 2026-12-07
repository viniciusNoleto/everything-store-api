package noleto.vinicius.a.everything.store.api.modules.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Atributo de um produto novo com as opções, na ordem de exibição (ex.: Cor → [Azul, Vermelho]). */
public record AttributeRequest(
    @NotBlank @Size(max = 50) String name,
    @NotEmpty @Size(max = 50) List<@NotBlank @Size(max = 100) String> options
) {
}
