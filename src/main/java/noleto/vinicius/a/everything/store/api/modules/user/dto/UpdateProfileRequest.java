package noleto.vinicius.a.everything.store.api.modules.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Dados que o próprio cliente edita (o e-mail fica de fora por enquanto). `phone` e `document` aceitam máscara
 * ("(11) 98765-4321", "123.456.789-09") e vazio/null para apagar; a regra de cada um fica em {@code UpdateProfile}.
 */
public record UpdateProfileRequest(
    @NotBlank @Size(max = 255) String name,
    @Size(max = 20) String phone,
    @Size(max = 20) String document
) {
}
