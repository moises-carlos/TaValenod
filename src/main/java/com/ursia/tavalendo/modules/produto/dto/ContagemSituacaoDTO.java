package com.ursia.tavalendo.modules.produto.dto;

import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;

/** Quantidade de produtos ativos de uma loja em uma situação de validade (consulta agregada). */
public record ContagemSituacaoDTO(Long estabelecimentoId, SituacaoValidade situacao, Long total) {
}
