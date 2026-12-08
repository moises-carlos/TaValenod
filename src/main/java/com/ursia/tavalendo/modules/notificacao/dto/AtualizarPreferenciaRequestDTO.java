package com.ursia.tavalendo.modules.notificacao.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

/**
 * Novas preferências de alerta.
 *
 * @param horarioEnvio horário do resumo diário, no formato HH:mm (fuso America/Recife)
 */
public record AtualizarPreferenciaRequestDTO(
        @NotNull(message = "Informe se o canal push está ativo.")
        Boolean canalPush,

        @NotNull(message = "Informe se o canal Telegram está ativo.")
        Boolean canalTelegram,

        @NotNull(message = "Informe se produtos em atenção entram no resumo.")
        Boolean incluirAtencao,

        @NotNull(message = "O horário do resumo é obrigatório.")
        LocalTime horarioEnvio
) {
}
