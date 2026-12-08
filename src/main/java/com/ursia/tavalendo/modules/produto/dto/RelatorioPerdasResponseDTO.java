package com.ursia.tavalendo.modules.produto.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Relatório de perdas de um período. Perda é o que foi DESCARTADO, valorizado a preço de custo.
 * VENDIDO e RETIRADO aparecem em {@code porMotivo} mas não entram em {@code valorTotalPerdido}.
 *
 * @param unidadesDescartadasSemCusto unidades descartadas sem preço de custo (valor subestimado)
 */
public record RelatorioPerdasResponseDTO(
        LocalDate inicio,
        LocalDate fim,
        BigDecimal valorTotalPerdido,
        long unidadesDescartadasSemCusto,
        List<ResumoMotivoDTO> porMotivo,
        List<ResumoCategoriaPerdaDTO> perdasPorCategoria
) {
}
