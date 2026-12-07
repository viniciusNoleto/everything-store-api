package noleto.vinicius.a.everything.store.api.common.exception;

import java.util.Map;

/**
 * Corpo de toda resposta de erro. `errors` só vem em falha de validação (campo → mensagem).
 */
public record ErrorResponse(String message, Map<String, String> errors) {

    public static ErrorResponse of(String message) {
        return new ErrorResponse(message, null);
    }
}
