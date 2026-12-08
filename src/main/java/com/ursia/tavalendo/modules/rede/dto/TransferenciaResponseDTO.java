package com.ursia.tavalendo.modules.rede.dto;

import com.ursia.tavalendo.modules.rede.model.TransferenciaProduto;

import java.time.LocalDate;

/** Transferência de produto entre lojas, com quem a registrou. */
public record TransferenciaResponseDTO(
        Long id,
        String produtoNome,
        Integer quantidade,
        Long origemId,
        String origemNome,
        Long destinoId,
        String destinoNome,
        Long produtoDestinoId,
        LocalDate dataTransferencia,
        String registradoPor
) {
    public static TransferenciaResponseDTO deEntidade(TransferenciaProduto t) {
        return new TransferenciaResponseDTO(
                t.getId(), t.getProdutoNome(), t.getQuantidade(),
                t.getEstabelecimentoOrigemId(), t.getEstabelecimentoOrigemNome(),
                t.getEstabelecimentoDestinoId(), t.getEstabelecimentoDestinoNome(),
                t.getProdutoDestinoId(), t.getDataTransferencia(), t.getCriadoPor());
    }
}
