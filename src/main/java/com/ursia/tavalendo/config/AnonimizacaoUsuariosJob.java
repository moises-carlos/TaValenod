package com.ursia.tavalendo.config;

import com.ursia.tavalendo.modules.usuario.service.AnonimizacaoUsuarioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/** Job diário de retenção LGPD: anonimiza usuários desativados além do prazo configurado. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnonimizacaoUsuariosJob {

    private final AnonimizacaoUsuarioService anonimizacaoService;
    private final Clock clock;

    @Value("${tavalendo.lgpd.retencao-usuario-inativo-dias:365}")
    private long retencaoDias;

    @Scheduled(cron = "0 0 4 * * *", zone = "America/Recife")
    public void executar() {
        int total = anonimizacaoService.anonimizarInativosAntesDe(LocalDateTime.now(clock).minusDays(retencaoDias));
        log.info("Anonimização LGPD: {} usuário(s) tratado(s).", total);
    }
}
