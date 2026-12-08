package com.ursia.tavalendo.modules.rede.dto;

import com.ursia.tavalendo.modules.produto.dto.DashboardResponseDTO;

import java.util.List;

/**
 * Dashboard consolidado de uma rede: total da rede e o detalhe de cada loja ativa.
 */
public record DashboardRedeResponseDTO(
        Long redeId,
        String redeNome,
        DashboardResponseDTO consolidado,
        List<LojaDashboardDTO> lojas
) {
    public record LojaDashboardDTO(Long estabelecimentoId, String nome, DashboardResponseDTO dashboard) {
    }
}
