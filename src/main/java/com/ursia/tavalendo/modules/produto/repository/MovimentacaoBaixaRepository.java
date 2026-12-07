package com.ursia.tavalendo.modules.produto.repository;

import com.ursia.tavalendo.modules.produto.dto.ResumoCategoriaPerdaDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoLojaPerdaDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoMotivoDTO;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Repositório das movimentações de baixa, com consultas agregadas para o relatório de perdas.
 */
@Repository
public interface MovimentacaoBaixaRepository extends JpaRepository<MovimentacaoBaixa, Long>,
        JpaSpecificationExecutor<MovimentacaoBaixa> {

    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.ResumoMotivoDTO(
                       m.motivo, SUM(m.quantidade), SUM(m.quantidade * m.precoCustoUnitario))
              FROM MovimentacaoBaixa m
             WHERE m.estabelecimentoId = :estabelecimentoId
               AND m.dataBaixa BETWEEN :inicio AND :fim
             GROUP BY m.motivo
             ORDER BY m.motivo
            """)
    List<ResumoMotivoDTO> resumirPorMotivo(
            @Param("estabelecimentoId") Long estabelecimentoId,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.ResumoCategoriaPerdaDTO(
                       m.categoria, SUM(m.quantidade), SUM(m.quantidade * m.precoCustoUnitario))
              FROM MovimentacaoBaixa m
             WHERE m.estabelecimentoId = :estabelecimentoId
               AND m.motivo = com.ursia.tavalendo.modules.produto.model.MotivoBaixa.DESCARTADO
               AND m.dataBaixa BETWEEN :inicio AND :fim
             GROUP BY m.categoria
             ORDER BY SUM(m.quantidade * m.precoCustoUnitario) DESC NULLS LAST
            """)
    List<ResumoCategoriaPerdaDTO> resumirPerdasPorCategoria(
            @Param("estabelecimentoId") Long estabelecimentoId,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    /** Perdas (descartes) por loja, para vários estabelecimentos de uma vez. */
    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.ResumoLojaPerdaDTO(
                       m.estabelecimentoId, SUM(m.quantidade), SUM(m.quantidade * m.precoCustoUnitario))
              FROM MovimentacaoBaixa m
             WHERE m.estabelecimentoId IN :ids
               AND m.motivo = com.ursia.tavalendo.modules.produto.model.MotivoBaixa.DESCARTADO
               AND m.dataBaixa BETWEEN :inicio AND :fim
             GROUP BY m.estabelecimentoId
            """)
    List<ResumoLojaPerdaDTO> resumirPerdasPorLoja(
            @Param("ids") Collection<Long> ids,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.ResumoMotivoDTO(
                       m.motivo, SUM(m.quantidade), SUM(m.quantidade * m.precoCustoUnitario))
              FROM MovimentacaoBaixa m
             WHERE m.estabelecimentoId IN :ids
               AND m.dataBaixa BETWEEN :inicio AND :fim
             GROUP BY m.motivo
             ORDER BY m.motivo
            """)
    List<ResumoMotivoDTO> resumirPorMotivoDeLojas(
            @Param("ids") Collection<Long> ids,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    @Query("""
            SELECT COALESCE(SUM(m.quantidade), 0)
              FROM MovimentacaoBaixa m
             WHERE m.estabelecimentoId IN :ids
               AND m.motivo = com.ursia.tavalendo.modules.produto.model.MotivoBaixa.DESCARTADO
               AND m.precoCustoUnitario IS NULL
               AND m.dataBaixa BETWEEN :inicio AND :fim
            """)
    long somarDescartadasSemCustoDeLojas(
            @Param("ids") Collection<Long> ids,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    /** Unidades descartadas sem preço de custo informado (não entram no valor perdido). */
    @Query("""
            SELECT COALESCE(SUM(m.quantidade), 0)
              FROM MovimentacaoBaixa m
             WHERE m.estabelecimentoId = :estabelecimentoId
               AND m.motivo = com.ursia.tavalendo.modules.produto.model.MotivoBaixa.DESCARTADO
               AND m.precoCustoUnitario IS NULL
               AND m.dataBaixa BETWEEN :inicio AND :fim
            """)
    long somarDescartadasSemCusto(
            @Param("estabelecimentoId") Long estabelecimentoId,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);
}
