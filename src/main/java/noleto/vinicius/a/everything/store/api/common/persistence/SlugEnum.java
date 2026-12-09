package noleto.vinicius.a.everything.store.api.common.persistence;

import com.fasterxml.jackson.annotation.JsonValue;

/** Enum que trafega pelo slug (`awaiting_payment`), no JSON (`@JsonValue`) e no banco ({@link SlugEnumConverter}). */
public interface SlugEnum {

    @JsonValue
    String slug();
}
