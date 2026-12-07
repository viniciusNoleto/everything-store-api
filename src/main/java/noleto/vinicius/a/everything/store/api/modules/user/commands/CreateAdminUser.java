package noleto.vinicius.a.everything.store.api.modules.user.commands;

import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria a conta admin (idempotente). Se já existe uma conta comum com o e-mail, recusa:
 * nunca promove uma conta existente (quem a cadastrou viraria admin).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CreateAdminUser {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void handle(String name, String email, String password) {
        String normalized = email.trim().toLowerCase();
        var existing = users.findByEmail(normalized);

        if (existing.isPresent()) {
            if (!existing.get().isAdmin()) {
                throw new IllegalStateException("Já existe uma conta comum com o e-mail do admin: " + normalized);
            }
            return;
        }

        User admin = new User(name.trim(), normalized, passwordEncoder.encode(password));
        admin.promoteToAdmin();
        users.save(admin);
        log.info("Conta admin criada: {}", normalized);
    }
}
