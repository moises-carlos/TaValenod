package com.ursia.tavalendo.modules.notificacao.model;

/** Como o conteúdo da notificação é montado. */
public enum TipoNotificacao {
    /** Título e texto escritos pelo ADMIN. */
    MENSAGEM,
    /** Resumo de validade da loja no momento do envio (mesmo texto do resumo diário). */
    RESUMO_VALIDADE,
    /** Lista de produtos escolhidos pelo ADMIN, com o prazo de cada um. */
    PRODUTOS
}
