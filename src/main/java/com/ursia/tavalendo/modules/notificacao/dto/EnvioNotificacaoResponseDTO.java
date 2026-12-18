package com.ursia.tavalendo.modules.notificacao.dto;

import java.util.List;

/**
 * Resultado de um envio: as notificações gravadas (uma por loja) e as lojas que ficaram de fora,
 * com o motivo.
 */
public record EnvioNotificacaoResponseDTO(
        String lote,
        List<NotificacaoAdminResponseDTO> enviadas,
        List<PreviaNotificacaoDTO> ignoradas
) {
}
