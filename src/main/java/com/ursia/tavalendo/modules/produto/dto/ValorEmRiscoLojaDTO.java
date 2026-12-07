package com.ursia.tavalendo.modules.produto.dto;

import java.math.BigDecimal;

/** Valor em risco (quantidade x custo) de uma loja (consulta agregada). */
public record ValorEmRiscoLojaDTO(Long estabelecimentoId, BigDecimal valor) {

    public ValorEmRiscoLojaDTO {
        valor = valor != null ? valor : BigDecimal.ZERO;
    }
}
