package noleto.vinicius.a.everything.store.api.common.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Casos do {@link GlobalExceptionHandler} que nenhum endpoint real dispara hoje: um controller só de teste
 * (registrado pela @TestConfiguration abaixo, que vale apenas para esta classe) provoca cada um.
 */
class ErrorHandlingApiTest extends IntegrationTest {

    @TestConfiguration
    static class ProbeConfig {
        @Bean
        ProbeController probeController() {
            return new ProbeController();
        }
    }

    @ResponseStatus(HttpStatus.GONE)
    static class GoneException extends RuntimeException {
        GoneException() {
            super("Este recurso foi removido.");
        }
    }

    @ResponseStatus(code = HttpStatus.CONFLICT, reason = "Pedido já fechado.")
    static class ClosedException extends RuntimeException {
    }

    @RestController
    @RequestMapping("/api/test-errors")
    static class ProbeController {

        @GetMapping("/page")
        int page(@RequestParam("p") @Min(1) int page) {
            return page;
        }

        @PostMapping("/variants")
        int variants(@RequestBody List<@Valid VariantRequest> variants) {
            return variants.size();
        }

        @GetMapping("/required")
        String required(@RequestParam String search) {
            return search;
        }

        @GetMapping("/gone")
        void gone() {
            throw new GoneException();
        }

        @GetMapping("/closed")
        void closed() {
            throw new ClosedException();
        }

        @GetMapping("/status")
        void status() {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Calma aí.");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("detalhe interno");
        }
    }

    @Test
    void constraintOnRequestParamAnswers422WithTheNameTheClientUses() throws Exception {
        perform(get("/api/test-errors/page").param("p", "0"), null, null)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.message").value("Dados inválidos."))
            .andExpect(jsonPath("$.errors.p").exists());

        perform(get("/api/test-errors/page").param("p", "1"), null, null)
            .andExpect(status().isOk());
    }

    @Test
    void invalidItemOfAListBodyAnswers422WithIndexAndField() throws Exception {
        perform(post("/api/test-errors/variants"), null, """
            [
              {"sku": "OK-1", "price": 10, "stock": 1},
              {"sku": "", "price": -1, "stock": 1}
            ]
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors['variants[1].sku']").exists())
            .andExpect(jsonPath("$.errors['variants[1].price']").exists())
            .andExpect(jsonPath("$.errors['variants[0].sku']").doesNotExist());
    }

    @Test
    void springExceptionsKeepTheirOwnStatus() throws Exception {
        // Parâmetro obrigatório ausente: antes caía no pega-tudo e virava 500.
        perform(get("/api/test-errors/required"), null, null)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Requisição inválida."));

        // Content-Type que o endpoint não aceita (endpoint real).
        mvc.perform(post("/api/auth/login").contentType(MediaType.TEXT_PLAIN).content("x"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.message").value("Tipo de conteúdo não suportado."));

        perform(get("/api/test-errors/status"), null, null)
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.message").value("Calma aí."));
    }

    @Test
    void exceptionClassesAnnotatedWithResponseStatusKeepTheirStatus() throws Exception {
        perform(get("/api/test-errors/gone"), null, null)
            .andExpect(status().isGone())
            .andExpect(jsonPath("$.message").value("Este recurso foi removido."));

        perform(get("/api/test-errors/closed"), null, null)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Pedido já fechado."));
    }

    @Test
    void unexpectedErrorsStill500WithoutLeakingDetails() throws Exception {
        perform(get("/api/test-errors/boom"), null, null)
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.message").value("Erro interno do servidor."));
    }
}
