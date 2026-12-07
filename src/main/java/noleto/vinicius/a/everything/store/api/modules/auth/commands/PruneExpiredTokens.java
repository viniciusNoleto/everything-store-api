package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.AccessTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Apaga tokens vencidos, todo dia às 3h. Refresh revogado <b>e ainda não vencido</b> fica: é ele que
 * detecta o reuso de uma cópia antiga e revoga a família. Depois de vencido, reapresentá-lo já dá 401.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PruneExpiredTokens {

    private final AccessTokenRepository accessTokens;
    private final RefreshTokenRepository refreshTokens;

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void handle() {
        Instant now = Instant.now();
        int access = accessTokens.deleteExpired(now);
        int refresh = refreshTokens.deleteExpired(now);

        log.info("auth.prune_tokens access_tokens={} refresh_tokens={}", access, refresh);
    }
}
