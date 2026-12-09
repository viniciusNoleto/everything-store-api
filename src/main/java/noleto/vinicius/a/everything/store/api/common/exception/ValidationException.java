package noleto.vinicius.a.everything.store.api.common.exception;

import lombok.Getter;

import java.util.Map;

/**
 * Validação que o Bean Validation não expressa (CPF, regra entre campos): sai como o 422 dele, `Dados inválidos.` com
 * o erro no campo (`errors`), para o front mostrar junto do campo.
 */
@Getter
public class ValidationException extends RuntimeException {

    private final Map<String, String> errors;

    public ValidationException(Map<String, String> errors) {
        super("Dados inválidos.");
        this.errors = errors;
    }

    public static ValidationException field(String field, String message) {
        return new ValidationException(Map.of(field, message));
    }
}
