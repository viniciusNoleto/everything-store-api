package noleto.vinicius.a.everything.store.api.modules.user.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.common.exception.ValidationException;
import noleto.vinicius.a.everything.store.api.modules.user.Cpf;
import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UpdateProfileRequest;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * O cliente edita o próprio perfil: nome, telefone e CPF (opcionais, guardados só com dígitos). Telefone e CPF
 * inválidos respondem 422 com o erro no campo, como a validação do Bean Validation.
 */
@Component
@RequiredArgsConstructor
public class UpdateProfile {

    private final UserRepository users;

    @Transactional
    public UserResponse handle(Long userId, UpdateProfileRequest request) {
        User user = users.findById(userId).orElseThrow(ApiException::unauthorized);

        String phone = digits(request.phone());
        String document = digits(request.document());

        if (phone != null && (phone.length() < 10 || phone.length() > 11)) {
            throw ValidationException.field("phone", "informe o DDD e o número (10 ou 11 dígitos)");
        }

        if (document != null && !Cpf.isValid(document)) {
            throw ValidationException.field("document", "CPF inválido");
        }

        user.setName(request.name().trim());
        user.setPhone(phone);
        user.setDocument(document);

        return UserResponse.from(users.saveAndFlush(user));
    }

    /** Só os dígitos; vazio vira null (apaga o campo). */
    private static String digits(String value) {
        if (value == null) {
            return null;
        }

        String digits = value.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }
}
