package com.ursia.tavalendo.modules.notificacao.dto;

/**
 * Como a notificação fica em uma loja: título, texto e quantos usuários recebem.
 *
 * @param motivoIgnorada preenchido quando a loja fica de fora (ex.: sem gerente ativo, nada a avisar)
 */
public record PreviaNotificacaoDTO(
        Long estabelecimentoId,
        String estabelecimentoNome,
        int destinatarios,
        String titulo,
        String mensagem,
        String motivoIgnorada
) {
}
