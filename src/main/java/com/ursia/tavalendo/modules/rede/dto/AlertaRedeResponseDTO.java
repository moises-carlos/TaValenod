package com.ursia.tavalendo.modules.rede.dto;

import com.ursia.tavalendo.modules.produto.dto.ProdutoResponseDTO;

/** Produto em alerta (atenção, crítico ou vencido) com a loja a que pertence. */
public record AlertaRedeResponseDTO(Long estabelecimentoId, String estabelecimentoNome, ProdutoResponseDTO produto) {
}
