package noleto.vinicius.a.everything.store.api.modules.product.dto;

import noleto.vinicius.a.everything.store.api.modules.product.Product;

import java.util.List;
import java.util.UUID;

/**
 * Página do produto: os atributos com as opções (para montar o seletor) e todas as variantes.
 * O cliente casa a escolha do usuário com `variants[].attributes` (ID do atributo → ID da opção).
 */
public record ProductResponse(UUID id, String name, List<AttributeResponse> attributes, List<VariantResponse> variants) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
            product.getId(),
            product.getName(),
            product.getAttributes().stream().map(AttributeResponse::from).toList(),
            product.getVariants().stream().map(VariantResponse::from).toList()
        );
    }
}
