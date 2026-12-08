package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.modules.notificacao.model.CanalNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.EnvioResumo;
import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;
import com.ursia.tavalendo.modules.notificacao.repository.EnvioResumoRepository;
import com.ursia.tavalendo.modules.notificacao.repository.PreferenciaNotificacaoRepository;
import com.ursia.tavalendo.modules.notificacao.service.ResumoDiarioService.Resumo;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Job que roda a cada minuto e entrega o resumo diário de validade a quem já passou do seu horário
 * e ainda não o recebeu no dia. A idempotência vem da constraint única de {@link EnvioResumo}:
 * cada (usuário, dia, canal) é processado no máximo uma vez, mesmo com mais de uma instância da API.
 * Se o horário já passou quando o app volta do ar, o resumo sai assim que o job roda.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "tavalendo.notificacao.job.habilitado", havingValue = "true", matchIfMissing = true)
public class ResumoDiarioJob {

    private final PreferenciaNotificacaoRepository preferenciaRepository;
    private final EnvioResumoRepository envioResumoRepository;
    private final ResumoDiarioService resumoDiarioService;
    private final EntregaNotificacaoService entregaService;
    private final Clock clock;

    @Scheduled(cron = "0 * * * * *", zone = "America/Recife")
    public void executar() {
        processar(LocalDateTime.now(clock));
    }

    /** Separado de {@link #executar()} para permitir testes com horário controlado. */
    public void processar(LocalDateTime agora) {
        for (PreferenciaNotificacao preferencia : preferenciaRepository.buscarAtivasParaEnvio()) {
            if (preferencia.getHorarioEnvio().isAfter(agora.toLocalTime())) {
                continue;
            }
            try {
                processarUsuario(preferencia, agora);
            } catch (Exception e) {
                // Um usuário com problema não pode impedir os demais.
                log.error("Falha ao processar resumo diário do usuário {}: {}",
                        preferencia.getUsuario().getId(), e.getClass().getSimpleName());
            }
        }
    }

    private void processarUsuario(PreferenciaNotificacao preferencia, LocalDateTime agora) {
        Usuario usuario = preferencia.getUsuario();
        LocalDate hoje = agora.toLocalDate();
        Optional<Resumo> resumo = null; // calculado sob demanda, uma vez por usuário

        if (preferencia.isCanalPush() && entregaService.possuiDispositivos(usuario.getId())
                && reservarEnvio(usuario.getId(), hoje, CanalNotificacao.PUSH, agora)) {
            resumo = montar(usuario, preferencia, hoje);
            resumo.ifPresent(r -> {
                boolean ok = entregaService.enviarPush(usuario.getId(), r.tituloPush(), r.corpoPush(), r.dados());
                log.info("Resumo diário por push (usuário {}): {}", usuario.getId(), ok ? "enviado" : "falhou");
            });
        }

        if (preferencia.isCanalTelegram() && preferencia.telegramVinculado()
                && reservarEnvio(usuario.getId(), hoje, CanalNotificacao.TELEGRAM, agora)) {
            if (resumo == null) {
                resumo = montar(usuario, preferencia, hoje);
            }
            resumo.ifPresent(r -> {
                boolean ok = entregaService.enviarTelegram(preferencia.getTelegramChatId(), r.texto());
                log.info("Resumo diário por Telegram (usuário {}): {}", usuario.getId(), ok ? "enviado" : "falhou");
            });
        }
    }

    private Optional<Resumo> montar(Usuario usuario, PreferenciaNotificacao preferencia, LocalDate hoje) {
        return resumoDiarioService.montar(usuario.getEstabelecimento(), preferencia.isIncluirAtencao(), hoje);
    }

    /**
     * Registra o processamento do dia para o canal. Retorna false se já havia registro
     * (outro ciclo ou outra instância já cuidou disso).
     */
    private boolean reservarEnvio(Long usuarioId, LocalDate dia, CanalNotificacao canal, LocalDateTime agora) {
        if (envioResumoRepository.existsByUsuarioIdAndDataEnvioAndCanal(usuarioId, dia, canal)) {
            return false;
        }
        try {
            envioResumoRepository.saveAndFlush(EnvioResumo.builder()
                    .usuarioId(usuarioId).dataEnvio(dia).canal(canal).enviadoEm(agora).build());
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }
}
