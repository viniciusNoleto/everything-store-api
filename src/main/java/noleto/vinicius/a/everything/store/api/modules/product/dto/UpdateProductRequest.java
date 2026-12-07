package noleto.vinicius.a.everything.store.api.modules.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProductRequest(@NotBlank @Size(max = 255) String name) {
}
