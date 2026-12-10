package noleto.vinicius.a.everything.store.api.common.persistence;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Enum que trafega pelo slug (`awaiting_payment`), no JSON (`@JsonValue`) e no banco ({@link SlugEnumConverter}). O slug
 * é o nome da constante em minúsculas: renomear uma constante muda o valor gravado (exige migration).
 */
public interface SlugEnum {

    @JsonValue
    default String slug() {
        return ((Enum<?>) this).name().toLowerCase(Locale.ROOT);
    }

    static <E extends Enum<E> & SlugEnum> Optional<E> fromSlug(Class<E> type, String slug) {
        return Arrays.stream(type.getEnumConstants()).filter(value -> value.slug().equals(slug)).findFirst();
    }
}
