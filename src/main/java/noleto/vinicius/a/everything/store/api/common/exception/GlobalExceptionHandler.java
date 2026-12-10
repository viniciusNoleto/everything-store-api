package noleto.vinicius.a.everything.store.api.common.exception;

import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGatewayException;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.StringUtils;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException exception) {
        return ResponseEntity.status(exception.getStatus()).body(ErrorResponse.of(exception.getMessage()));
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleRuleValidation(ValidationException exception) {
        return invalid(exception.getErrors());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
            .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        return invalid(errors);
    }

    /**
     * Validação de método do Spring (6.1+): restrições direto nos parâmetros do controller
     * (`@RequestParam @Min(1) int page`) ou nos itens de um corpo que é lista (`List<@Valid VariantRequest>`).
     * Mesmo formato do {@link #handleValidation}: chave = parâmetro (com índice e campo quando houver).
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException exception) {
        if (exception.getStatusCode().is5xxServerError()) {
            // Violação no valor de RETORNO: erro do servidor, não do cliente.
            return handleUnexpected(exception);
        }

        Map<String, String> errors = new LinkedHashMap<>();

        for (ParameterValidationResult result : exception.getParameterValidationResults()) {
            String path = path(result);

            if (result instanceof ParameterErrors parameterErrors) {
                parameterErrors.getFieldErrors()
                    .forEach(error -> errors.putIfAbsent(path + "." + error.getField(), error.getDefaultMessage()));
                parameterErrors.getGlobalErrors()
                    .forEach(error -> errors.putIfAbsent(path, error.getDefaultMessage()));
            } else {
                result.getResolvableErrors()
                    .forEach(error -> errors.putIfAbsent(path, error.getDefaultMessage()));
            }
        }

        return invalid(errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest().body(ErrorResponse.of("Corpo da requisição inválido."));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse.of("Recurso não encontrado."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse.of("Recurso não encontrado."));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethod(HttpRequestMethodNotSupportedException exception) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(ErrorResponse.of("Método não permitido."));
    }

    /**
     * Rede de segurança para as corridas que escapam das checagens dos casos de uso
     * (dois cadastros simultâneos com o mesmo e-mail etc.): o índice único decide.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleIntegrity(DataIntegrityViolationException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ErrorResponse.of("Conflito com um registro existente."));
    }

    /** O PSP não respondeu (o erro já ficou anotado no pagamento): o cliente tenta de novo, o PSP reenvia o webhook. */
    @ExceptionHandler(PixGatewayException.class)
    public ResponseEntity<ErrorResponse> handleGateway(PixGatewayException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(ErrorResponse.of("Não conseguimos falar com o banco agora. Tente de novo em instantes."));
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleLock(PessimisticLockingFailureException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.of("Tente novamente."));
    }

    /**
     * Pega-tudo. Antes de responder 500, respeita o status que a própria exceção declara: exceções do Spring
     * que já sabem o seu (parâmetro obrigatório ausente → 400, Content-Type não suportado → 415,
     * {@link ResponseStatusException}...) e classes de exceção anotadas com {@link ResponseStatus}.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        HttpStatusCode status = statusOf(exception);

        if (status.is5xxServerError()) {
            log.error("Erro inesperado", exception);
            return ResponseEntity.status(status).body(ErrorResponse.of("Erro interno do servidor."));
        }

        return ResponseEntity.status(status).body(ErrorResponse.of(messageOf(exception, status)));
    }

    private static ResponseEntity<ErrorResponse> invalid(Map<String, String> errors) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
            .body(new ErrorResponse("Dados inválidos.", errors));
    }

    private static HttpStatusCode statusOf(Exception exception) {
        if (exception instanceof org.springframework.web.ErrorResponse springError) {
            return springError.getStatusCode();
        }

        ResponseStatus annotation = AnnotatedElementUtils.findMergedAnnotation(exception.getClass(), ResponseStatus.class);
        return annotation != null ? annotation.code() : HttpStatus.INTERNAL_SERVER_ERROR;
    }

    /** Texto escolhido por quem lançou a exceção (como na {@link ApiException}); senão, um padrão pelo status. */
    private static String messageOf(Exception exception, HttpStatusCode status) {
        if (exception instanceof ResponseStatusException statusException && StringUtils.hasText(statusException.getReason())) {
            return statusException.getReason();
        }

        ResponseStatus annotation = AnnotatedElementUtils.findMergedAnnotation(exception.getClass(), ResponseStatus.class);

        if (annotation != null) {
            if (StringUtils.hasText(annotation.reason())) {
                return annotation.reason();
            }
            if (StringUtils.hasText(exception.getMessage())) {
                return exception.getMessage();
            }
        }

        return switch (status.value()) {
            case 401 -> "Não autenticado.";
            case 403 -> "Sem permissão para esta ação.";
            case 404 -> "Recurso não encontrado.";
            case 405 -> "Método não permitido.";
            case 406 -> "Formato de resposta não suportado.";
            case 409 -> "Conflito com um registro existente.";
            case 413 -> "Requisição grande demais.";
            case 415 -> "Tipo de conteúdo não suportado.";
            default -> "Requisição inválida.";
        };
    }

    /** Nome do parâmetro como o cliente o vê, com índice/chave quando o erro é de um item de lista ou mapa. */
    private static String path(ParameterValidationResult result) {
        String name = clientName(result.getMethodParameter());

        if (result.getContainerIndex() != null) {
            return name + "[" + result.getContainerIndex() + "]";
        }
        if (result.getContainerKey() != null) {
            return name + "[" + result.getContainerKey() + "]";
        }
        return name;
    }

    private static String clientName(MethodParameter parameter) {
        RequestParam requestParam = parameter.getParameterAnnotation(RequestParam.class);
        if (requestParam != null && StringUtils.hasText(requestParam.name())) {
            return requestParam.name();
        }

        PathVariable pathVariable = parameter.getParameterAnnotation(PathVariable.class);
        if (pathVariable != null && StringUtils.hasText(pathVariable.name())) {
            return pathVariable.name();
        }

        String name = parameter.getParameterName();
        return name != null ? name : "arg" + parameter.getParameterIndex();
    }
}
