package com.ursia.tavalendo.modules.produto.model;

/**
 * Motivo pelo qual um produto foi retirado de circulação.
 */
public enum MotivoBaixa {
    VENDIDO,
    DESCARTADO,
    RETIRADO,
    /** Saída por transferência para outra loja da rede (não é perda). */
    TRANSFERIDO,
    /** Correção de estoque (contagem errada, cadastro duplicado): não é perda nem venda. */
    AJUSTE
}