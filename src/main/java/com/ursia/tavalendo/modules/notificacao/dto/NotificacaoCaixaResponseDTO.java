package com.ursia.tavalendo.modules.notificacao.dto;

import com.ursia.tavalendo.modules.notificacao.model.CategoriaNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.Notificacao;
import com.ursia.tavalendo.modules.notificacao.model.NotificacaoDestinatario;
import com.ursia.tavalendo.modules.notificacao.model.TipoNotificacao;

import java.time.LocalDateTime;
import java.util.List;

/** Uma notificação na caixa de entrada do usuário da loja. {@code id} é o da notificação. */
public record NotificacaoCaixaResponseDTO(
        Long id,
        CategoriaNotificacao categoria,
        TipoNotificacao tipo,
        String titulo,
        String mensagem,
        List<Long> produtoIds,
        boolean lida,
        LocalDateTime criadoEm
) {

    public static NotificacaoCaixaResponseDTO de(NotificacaoDestinatario d) {
        Notificacao n = d.getNotificacao();
        return new NotificacaoCaixaResponseDTO(n.getId(), n.getCategoria(), n.getTipo(), n.getTitulo(),
                n.getMensagem(), List.copyOf(n.getProdutoIds()), d.getLidaEm() != null, n.getCriadoEm());
    }
}
