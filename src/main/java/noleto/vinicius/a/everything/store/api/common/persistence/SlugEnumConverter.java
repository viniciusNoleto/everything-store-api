package noleto.vinicius.a.everything.store.api.common.persistence;

import jakarta.persistence.AttributeConverter;


/** Grava o enum pelo slug (coluna VARCHAR). Cada enum declara o seu: `@Convert(converter = X.Converter.class)`. */
public abstract class SlugEnumConverter<E extends Enum<E> & SlugEnum> implements AttributeConverter<E, String> {

    private final Class<E> type;

    protected SlugEnumConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(E value) {
        return value == null ? null : value.slug();
    }

    @Override
    public E convertToEntityAttribute(String slug) {
        if (slug == null) {
            return null;
        }

        return SlugEnum.fromSlug(type, slug)
            .orElseThrow(() -> new IllegalStateException("Slug desconhecido para " + type.getSimpleName() + ": " + slug));
    }
}
