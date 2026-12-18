package com.ursia.tavalendo.config;

import com.ursia.tavalendo.modules.admin.service.LembreteAssinaturaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Job diário dos lembretes automáticos de cobrança (9h, horário de Recife). */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "tavalendo.assinatura.lembrete.habilitado", havingValue = "true", matchIfMissing = true)
public class LembreteAssinaturaJob {

    private final LembreteAssinaturaService lembreteService;

    @Scheduled(cron = "${tavalendo.assinatura.lembrete.cron:0 0 9 * * *}", zone = "America/Recife")
    public void executar() {
        try {
            log.info("Lembretes de cobrança: {} loja(s) avisada(s).", lembreteService.enviarLembretes());
        } catch (RuntimeException e) {
            log.error("Falha nos lembretes de cobrança", e);
        }
    }
}
