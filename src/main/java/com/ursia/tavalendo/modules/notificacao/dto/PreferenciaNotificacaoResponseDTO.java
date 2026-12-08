package com.ursia.tavalendo.modules.notificacao.dto;

import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;

import java.time.LocalTime;

/** Preferências de alerta do usuário logado. */
public record PreferenciaNotificacaoResponseDTO(
        boolean canalPush,
        boolean canalTelegram,
        boolean incluirAtencao,
        LocalTime horarioEnvio,
        boolean telegramVinculado,
        int dispositivosRegistrados
) {
    public static PreferenciaNotificacaoResponseDTO deEntidade(PreferenciaNotificacao p, int dispositivos) {
        return new PreferenciaNotificacaoResponseDTO(
                p.isCanalPush(), p.isCanalTelegram(), p.isIncluirAtencao(),
                p.getHorarioEnvio(), p.telegramVinculado(), dispositivos);
    }
}
