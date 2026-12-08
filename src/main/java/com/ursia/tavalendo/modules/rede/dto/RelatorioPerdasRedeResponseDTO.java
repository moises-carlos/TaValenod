package com.ursia.tavalendo.modules.rede.dto;

import com.ursia.tavalendo.modules.produto.dto.ResumoMotivoDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Perdas consolidadas da rede no período: só produtos DESCARTADOS contam como perda,
 * a preço de custo. Transferências entre lojas aparecem em {@code porMotivo}, mas não são perda.
 */
public record RelatorioPerdasRedeResponseDTO(
        LocalDate inicio,
        LocalDate fim,
        BigDecimal valorTotalPerdido,
        long unidadesDescartadas,
        long unidadesDescartadasSemCusto,
        List<PerdaLojaDTO> porLoja,
        List<ResumoMotivoDTO> porMotivo
) {
    public record PerdaLojaDTO(Long estabelecimentoId, String nome, long quantidade, BigDecimal valor) {
    }
}
