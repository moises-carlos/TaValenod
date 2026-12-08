package com.ursia.tavalendo.modules.usuario.model;

/**
 * Situação da assinatura (mensalidade) de um estabelecimento. A liberação é manual:
 * o ADMIN do sistema suspende ou reativa a loja conforme o pagamento.
 */
public enum SituacaoAssinatura {
    /** Acesso liberado. */
    ATIVA,
    /** Acesso bloqueado para todos os usuários da loja até a reativação. */
    SUSPENSA
}
