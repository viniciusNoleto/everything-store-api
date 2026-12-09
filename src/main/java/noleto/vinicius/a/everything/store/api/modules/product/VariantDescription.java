package noleto.vinicius.a.everything.store.api.modules.product;

import java.util.Comparator;
import java.util.Objects;
import java.util.stream.Collectors;

/** Como uma variante aparece fora da página do produto (carrinho, pedido): o rótulo das opções e a foto. */
public final class VariantDescription {

    private VariantDescription() {
    }

    /** Rótulos das opções na ordem dos atributos do produto ("Azul, M"); vazio em produto sem atributos. */
    public static String label(ProductVariant variant) {
        return variant.getProduct().getAttributes().stream()
            .sorted(Comparator.comparingInt(ProductAttribute::getPosition))
            .map(attribute -> {
                var optionId = variant.getAttributes().get(attribute.getId());
                return attribute.getOptions().stream()
                    .filter(option -> option.getId().equals(optionId))
                    .map(ProductAttributeOption::getLabel)
                    .findFirst()
                    .orElse(null);
            })
            .filter(Objects::nonNull)
            .collect(Collectors.joining(", "));
    }

    /** A capa da variante; sem foto própria, a primeira foto de outra variante do produto; null se nenhuma tem. */
    public static String imageUrl(ProductVariant variant) {
        if (!variant.getImages().isEmpty()) {
            return variant.getImages().getFirst().getUrl();
        }

        return variant.getProduct().getVariants().stream()
            .filter(candidate -> !candidate.getImages().isEmpty())
            .map(candidate -> candidate.getImages().getFirst().getUrl())
            .findFirst()
            .orElse(null);
    }
}
