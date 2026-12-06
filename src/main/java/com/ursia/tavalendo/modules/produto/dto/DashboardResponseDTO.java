package com.ursia.tavalendo.modules.produto.dto;

import java.math.BigDecimal;

/**
 * DTO de saída (Response) que consolida os indicadores numéricos do dashboard de validade,
 * agrupando o total de produtos ativos e as quantidades em cada status (OK, Atenção, Crítico e Vencido).
 * {@code valorEmRisco} soma quantidade x preço de custo dos produtos em Atenção, Crítico ou Vencido
 * (itens sem custo informado não entram).
 */
public record DashboardResponseDTO(
        long totalProdutos,
        long ok,
        long atencao,
        long critico,
        long vencidos,
        BigDecimal valorEmRisco
) {
}
