package com.ursia.tavalendo.modules.produto.dto;

import java.math.BigDecimal;

/**
 * Perda (produtos descartados) agrupada por categoria, em unidades e valor a preço de custo.
 */
public record ResumoCategoriaPerdaDTO(String categoria, Long quantidade, BigDecimal valor) {

    public ResumoCategoriaPerdaDTO {
        categoria = categoria != null ? categoria : "Sem categoria";
        quantidade = quantidade != null ? quantidade : 0L;
        valor = valor != null ? valor : BigDecimal.ZERO;
    }
}
