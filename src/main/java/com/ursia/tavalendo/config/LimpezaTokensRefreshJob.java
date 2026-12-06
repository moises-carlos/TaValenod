package com.ursia.tavalendo.config;

import com.ursia.tavalendo.modules.auth.repository.TokenRefreshRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Job diário que remove refresh tokens já expirados, evitando crescimento ilimitado da tabela.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LimpezaTokensRefreshJob {

    private final TokenRefreshRepository tokenRefreshRepository;
    private final Clock clock;

    @Scheduled(cron = "0 30 3 * * *", zone = "America/Recife")
    @Transactional
    public void limpar() {
        int removidos = tokenRefreshRepository.apagarExpiradosAntesDe(LocalDateTime.now(clock));
        log.info("Limpeza de refresh tokens expirados: {} removido(s).", removidos);
    }
}
