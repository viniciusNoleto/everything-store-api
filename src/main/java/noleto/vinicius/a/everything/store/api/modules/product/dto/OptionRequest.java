package noleto.vinicius.a.everything.store.api.modules.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nova opção para um atributo existente (ex.: a camiseta agora também em Verde). */
public record OptionRequest(@NotBlank @Size(max = 100) String label) {
}
