package com.ursia.tavalendo.modules.notificacao.dto;

import com.ursia.tavalendo.modules.notificacao.model.CategoriaNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.Notificacao;
import com.ursia.tavalendo.modules.notificacao.model.TipoNotificacao;

import java.time.LocalDateTime;

/** Uma notificação no histórico de envios do ADMIN, com leitura e entrega por canal. */
public record NotificacaoAdminResponseDTO(
        Long id,
        String lote,
        Long estabelecimentoId,
        String estabelecimentoNome,
        CategoriaNotificacao categoria,
        TipoNotificacao tipo,
        String titulo,
        String mensagem,
        int quantidadeProdutos,
        String enviadoPor,
        LocalDateTime criadoEm,
        long destinatarios,
        long lidas,
        long pushEnviados,
        long pushFalhas,
        long telegramEnviados,
        long telegramFalhas
) {

    public static NotificacaoAdminResponseDTO de(Notificacao n, ResumoEntregaDTO r) {
        return new NotificacaoAdminResponseDTO(
                n.getId(), n.getLote(), n.getEstabelecimento().getId(), n.getEstabelecimento().getNome(),
                n.getCategoria(), n.getTipo(), n.getTitulo(), n.getMensagem(), n.getProdutoIds().size(),
                n.getEnviadoPorEmail(), n.getCriadoEm(),
                valor(r.destinatarios()), valor(r.lidas()), valor(r.pushEnviados()), valor(r.pushFalhas()),
                valor(r.telegramEnviados()), valor(r.telegramFalhas()));
    }

    private static long valor(Long v) {
        return v == null ? 0 : v;
    }
}
