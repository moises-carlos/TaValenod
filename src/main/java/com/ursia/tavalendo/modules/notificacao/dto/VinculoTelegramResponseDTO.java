package com.ursia.tavalendo.modules.notificacao.dto;

import java.time.LocalDateTime;

/**
 * Código para vincular o Telegram. O usuário deve enviá-lo ao bot antes de {@code expiraEm}.
 *
 * @param botUsername username do bot (sem @), se configurado
 */
public record VinculoTelegramResponseDTO(
        String codigo,
        LocalDateTime expiraEm,
        String botUsername,
        String instrucao
) {
}
