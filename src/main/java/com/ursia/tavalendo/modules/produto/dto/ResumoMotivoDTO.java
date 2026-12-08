package com.ursia.tavalendo.modules.produto.dto;

import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;

import java.math.BigDecimal;

/**
 * Total de unidades baixadas por motivo e o valor correspondente a preço de custo.
 * Baixas sem preço de custo informado contribuem com quantidade, mas não com valor.
 */
public record ResumoMotivoDTO(MotivoBaixa motivo, Long quantidade, BigDecimal valor) {

    public ResumoMotivoDTO {
        quantidade = quantidade != null ? quantidade : 0L;
        valor = valor != null ? valor : BigDecimal.ZERO;
    }
}
