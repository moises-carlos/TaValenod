package com.ursia.tavalendo.modules.produto.dto;

import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO de saída de uma baixa registrada no histórico.
 *
 * @param valorCusto quantidade x preço de custo no momento da baixa (nulo se o custo não foi informado)
 * @param registradoPor e-mail de quem executou a baixa
 */
public record MovimentacaoBaixaResponseDTO(
        Long id,
        Long produtoId,
        String produtoNome,
        String categoria,
        Integer quantidade,
        MotivoBaixa motivo,
        LocalDate dataBaixa,
        BigDecimal precoCustoUnitario,
        BigDecimal valorCusto,
        String registradoPor
) {
    public static MovimentacaoBaixaResponseDTO deEntidade(MovimentacaoBaixa m) {
        BigDecimal valorCusto = m.getPrecoCustoUnitario() != null
                ? m.getPrecoCustoUnitario().multiply(BigDecimal.valueOf(m.getQuantidade()))
                : null;
        return new MovimentacaoBaixaResponseDTO(
                m.getId(),
                m.getProdutoId(),
                m.getProdutoNome(),
                m.getCategoria(),
                m.getQuantidade(),
                m.getMotivo(),
                m.getDataBaixa(),
                m.getPrecoCustoUnitario(),
                valorCusto,
                m.getCriadoPor()
        );
    }
}
