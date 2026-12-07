package noleto.vinicius.a.everything.store.api.modules.user;

import noleto.vinicius.a.everything.store.api.modules.user.commands.CreateAdminUser;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Na subida, cria a conta admin a partir de SEED_ADMIN_* (se as três estiverem definidas).
 */
@Component
@RequiredArgsConstructor
public class AdminUserSeeder implements ApplicationRunner {

    private final AdminSeedProperties properties;
    private final CreateAdminUser createAdminUser;

    @Override
    public void run(ApplicationArguments args) {
        if (isBlank(properties.name()) || isBlank(properties.email()) || isBlank(properties.password())) {
            return;
        }

        createAdminUser.handle(properties.name(), properties.email(), properties.password());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @ConfigurationProperties("app.seed.admin")
    public record AdminSeedProperties(String name, String email, String password) {
    }
}
