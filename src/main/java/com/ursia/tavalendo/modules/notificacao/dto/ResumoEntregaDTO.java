package com.ursia.tavalendo.modules.notificacao.dto;

/** Contagens de leitura e de entrega de uma notificação (consulta agregada). */
public record ResumoEntregaDTO(
        Long notificacaoId,
        Long destinatarios,
        Long lidas,
        Long pushEnviados,
        Long pushFalhas,
        Long telegramEnviados,
        Long telegramFalhas
) {

    public static ResumoEntregaDTO vazio(Long notificacaoId) {
        return new ResumoEntregaDTO(notificacaoId, 0L, 0L, 0L, 0L, 0L, 0L);
    }
}
