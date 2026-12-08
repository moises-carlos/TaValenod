package com.ursia.tavalendo.modules.notificacao.dto;

import com.ursia.tavalendo.modules.notificacao.model.CanalNotificacao;

import java.util.List;

/** Resultado do envio de uma mensagem de teste pelos canais ativos do usuário. */
public record TesteNotificacaoResponseDTO(
        List<CanalNotificacao> enviados,
        List<CanalNotificacao> falhas
) {
}
