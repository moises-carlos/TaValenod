package com.ursia.tavalendo.modules.notificacao.dto;

import com.ursia.tavalendo.modules.notificacao.model.CategoriaNotificacao;

import java.util.List;

/** Prévia de um envio, loja por loja, sem gravar nem entregar nada. */
public record PreviaEnvioResponseDTO(
        CategoriaNotificacao categoria,
        int totalDestinatarios,
        List<PreviaNotificacaoDTO> lojas
) {
}
