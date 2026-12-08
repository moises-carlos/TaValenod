package com.ursia.tavalendo.modules.admin.dto;

import com.ursia.tavalendo.modules.produto.dto.DashboardResponseDTO;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Painel geral do ADMIN: todas as lojas ativas, com a validade consolidada, as perdas do
 * período e a situação da assinatura de cada uma.
 *
 * @param referencia      dia usado nos cálculos (hoje)
 * @param inicioPerdas    início do período das perdas (padrão: 30 dias antes de hoje)
 * @param diasLojaParada  dias sem alteração em produtos para uma loja contar como parada
 */
public record AdminPainelResponseDTO(
        LocalDate referencia,
        LocalDate inicioPerdas,
        int diasLojaParada,
        int totalLojas,
        long assinaturasAtivas,
        long assinaturasVencidas,
        long assinaturasSuspensas,
        long assinaturasVencendo,
        long lojasParadas,
        DashboardResponseDTO validade,
        long unidadesDescartadas,
        BigDecimal valorPerdido,
        List<LojaPainelDTO> lojas
) {

    /**
     * Resumo de uma loja no painel.
     *
     * @param diasParaVencimento dias até o vencimento da assinatura (negativo = vencida); nulo se não informado
     * @param ultimaAtividade    última alteração em produtos da loja; nula se nunca cadastrou nada
     * @param parada             sem alteração em produtos há {@code diasLojaParada} dias ou mais
     */
    public record LojaPainelDTO(
            Long id,
            String nome,
            String cnpj,
            SituacaoAssinatura situacaoAssinatura,
            LocalDate assinaturaVenceEm,
            Long diasParaVencimento,
            DashboardResponseDTO validade,
            long unidadesDescartadas,
            BigDecimal valorPerdido,
            LocalDateTime ultimaAtividade,
            boolean parada
    ) {
    }
}
