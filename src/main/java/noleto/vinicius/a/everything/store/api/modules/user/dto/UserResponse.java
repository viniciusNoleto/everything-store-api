package noleto.vinicius.a.everything.store.api.modules.user.dto;

import noleto.vinicius.a.everything.store.api.modules.user.User;

import java.time.Instant;

public record UserResponse(Long id, String name, String email, boolean isAdmin, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.isAdmin(), user.getCreatedAt());
    }
}
