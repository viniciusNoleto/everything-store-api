package noleto.vinicius.a.everything.store.api.modules.user.dto;

import noleto.vinicius.a.everything.store.api.modules.user.User;

import java.time.Instant;

/** `phone` e `document` só com dígitos (null quando o cliente não informou). */
public record UserResponse(Long id, String name, String email, String phone, String document, boolean isAdmin, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getPhone(), user.getDocument(), user.isAdmin(), user.getCreatedAt());
    }
}
