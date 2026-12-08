package com.ursia.tavalendo.modules.produto.dto;

import java.math.BigDecimal;

/** Perda (descartes) de uma loja no período, em unidades e valor a preço de custo (consulta agregada). */
public record ResumoLojaPerdaDTO(Long estabelecimentoId, Long quantidade, BigDecimal valor) {

    public ResumoLojaPerdaDTO {
        quantidade = quantidade != null ? quantidade : 0L;
        valor = valor != null ? valor : BigDecimal.ZERO;
    }
}
