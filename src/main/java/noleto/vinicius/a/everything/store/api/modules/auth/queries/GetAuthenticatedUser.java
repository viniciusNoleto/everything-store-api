package noleto.vinicius.a.everything.store.api.modules.auth.queries;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class GetAuthenticatedUser {

    private final UserRepository users;

    @Transactional(readOnly = true)
    public UserResponse handle(Long userId) {
        return users.findById(userId).map(UserResponse::from).orElseThrow(ApiException::unauthorized);
    }
}
