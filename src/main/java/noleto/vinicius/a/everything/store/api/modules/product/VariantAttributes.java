package noleto.vinicius.a.everything.store.api.modules.product;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.dto.AttributeRequest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Regras dos atributos de um produto e da escolha de cada variante: exatamente uma opção de cada atributo
 * do produto, nem mais nem menos. Nomes de atributo e rótulos de opção não se repetem (ignorando maiúsculas).
 */
public final class VariantAttributes {

    private VariantAttributes() {
    }

    /** Valida os atributos de um produto novo e devolve nomes e rótulos sem espaços nas pontas. */
    public static List<AttributeRequest> normalizeAttributes(List<AttributeRequest> attributes) {
        if (attributes == null) {
            return List.of();
        }

        Set<String> names = new HashSet<>();

        return attributes.stream().map(attribute -> {
            String name = attribute.name().trim();

            if (!names.add(key(name))) {
                throw ApiException.unprocessable("Atributo repetido: " + name + ".");
            }

            Set<String> labels = new HashSet<>();

            List<String> options = attribute.options().stream().map(option -> {
                String label = option.trim();

                if (!labels.add(key(label))) {
                    throw ApiException.unprocessable("Opção repetida em \"" + name + "\": " + label + ".");
                }

                return label;
            }).toList();

            return new AttributeRequest(name, options);
        }).toList();
    }

    /**
     * Escolha de uma variante pelo nome do atributo e pelo rótulo da opção (ex.: {"Cor": "Azul"}),
     * usada na criação do produto, quando ainda não há IDs. Devolve ID do atributo → ID da opção.
     */
    public static Map<UUID, UUID> resolveByName(List<ProductAttribute> attributes, Map<String, String> chosen) {
        Map<String, String> byName = new HashMap<>();

        if (chosen != null) {
            chosen.forEach((name, label) -> {
                if (byName.put(key(name), label) != null) {
                    throw ApiException.unprocessable("Atributo repetido na variante: " + name + ".");
                }
            });
        }

        Map<UUID, UUID> resolved = new LinkedHashMap<>();

        for (ProductAttribute attribute : attributes) {
            String label = byName.remove(key(attribute.getName()));

            if (label == null || label.isBlank()) {
                throw ApiException.unprocessable("A variante precisa de uma opção para o atributo \"" + attribute.getName() + "\".");
            }

            ProductAttributeOption option = attribute.getOptions().stream()
                .filter(candidate -> key(candidate.getLabel()).equals(key(label)))
                .findFirst()
                .orElseThrow(() -> ApiException.unprocessable(
                    "\"" + label.trim() + "\" não é uma opção do atributo \"" + attribute.getName() + "\"."
                ));

            resolved.put(attribute.getId(), option.getId());
        }

        if (!byName.isEmpty()) {
            throw ApiException.unprocessable("A variante tem atributos que o produto não tem: " + String.join(", ", byName.keySet()) + ".");
        }

        return resolved;
    }

    /** Escolha de uma variante por IDs (ID do atributo → ID da opção), como a API devolve. */
    public static Map<UUID, UUID> validateIds(List<ProductAttribute> attributes, Map<UUID, UUID> chosen) {
        Map<UUID, UUID> remaining = chosen == null ? new HashMap<>() : new HashMap<>(chosen);
        Map<UUID, UUID> validated = new LinkedHashMap<>();

        for (ProductAttribute attribute : attributes) {
            UUID optionId = remaining.remove(attribute.getId());

            if (optionId == null) {
                throw ApiException.unprocessable("A variante precisa de uma opção para o atributo \"" + attribute.getName() + "\".");
            }

            boolean belongs = attribute.getOptions().stream().anyMatch(option -> option.getId().equals(optionId));

            if (!belongs) {
                throw ApiException.unprocessable("Opção " + optionId + " não pertence ao atributo \"" + attribute.getName() + "\".");
            }

            validated.put(attribute.getId(), optionId);
        }

        if (!remaining.isEmpty()) {
            throw ApiException.unprocessable("A variante tem atributos que o produto não tem: " + remaining.keySet() + ".");
        }

        return validated;
    }

    public static String key(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }
}
