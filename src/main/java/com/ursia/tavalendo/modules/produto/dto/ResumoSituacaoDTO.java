package com.ursia.tavalendo.modules.produto.dto;

import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;

import java.math.BigDecimal;

/**
 * Produtos ativos de uma loja em uma situação de validade (consulta agregada do dashboard).
 * {@code valorCusto} soma quantidade x preço de custo; é nulo se nenhum item tiver custo.
 */
public record ResumoSituacaoDTO(SituacaoValidade situacao, Long total, BigDecimal valorCusto) {
}
