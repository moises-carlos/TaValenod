package com.ursia.tavalendo.modules.produto.repository;

import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ursia.tavalendo.modules.produto.dto.ContagemSituacaoDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoSituacaoDTO;
import com.ursia.tavalendo.modules.produto.dto.UltimaAtividadeLojaDTO;
import com.ursia.tavalendo.modules.produto.dto.ValorEmRiscoLojaDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.Collection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para persistência e consultas personalizadas da entidade Produto.
 * JpaSpecificationExecutor habilita buscas dinâmicas e paginadas via ProdutoSpecification.
 */
@Repository
public interface ProdutoRepository extends JpaRepository<Produto, Long>,
        JpaSpecificationExecutor<Produto> {

    Optional<Produto> findFirstByEstabelecimentoIdAndCodigoBarrasOrderByAtivoDescCriadoEmDesc(
            Long estabelecimentoId, String codigoBarras);

    long countByEstabelecimentoIdAndAtivoTrue(Long estabelecimentoId);

    long countByEstabelecimentoIdAndSituacaoValidadeAndAtivoTrue(
            Long estabelecimentoId, SituacaoValidade situacaoValidade);

    List<Produto> findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(Long estabelecimentoId);

    List<Produto> findByEstabelecimentoIdAndSituacaoValidadeNotAndAtivoTrueOrderByDataValidadeAsc(
            Long estabelecimentoId, SituacaoValidade situacaoValidade);

    /** Produtos ativos nas situações informadas, do que vence primeiro ao que vence depois (paginado). */
    List<Produto> findByEstabelecimentoIdAndSituacaoValidadeInAndAtivoTrueOrderByDataValidadeAsc(
            Long estabelecimentoId, Collection<SituacaoValidade> situacoes, Pageable pageable);

    /** Contagem de produtos ativos por loja e situação, para vários estabelecimentos de uma vez. */
    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.ContagemSituacaoDTO(
                       p.estabelecimento.id, p.situacaoValidade, COUNT(p))
              FROM Produto p
             WHERE p.estabelecimento.id IN :ids AND p.ativo = true
             GROUP BY p.estabelecimento.id, p.situacaoValidade
            """)
    List<ContagemSituacaoDTO> contarPorEstabelecimentoESituacao(@Param("ids") Collection<Long> ids);

    /** Contagem e valor de custo dos produtos ativos da loja por situação: o dashboard em uma consulta. */
    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.ResumoSituacaoDTO(
                       p.situacaoValidade, COUNT(p), SUM(p.quantidade * p.precoCusto))
              FROM Produto p
             WHERE p.estabelecimento.id = :estabelecimentoId AND p.ativo = true
             GROUP BY p.situacaoValidade
            """)
    List<ResumoSituacaoDTO> resumirPorSituacao(@Param("estabelecimentoId") Long estabelecimentoId);

    /** Valor em risco (quantidade x custo de produtos fora da situação OK) por loja. */
    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.ValorEmRiscoLojaDTO(
                       p.estabelecimento.id, SUM(p.quantidade * p.precoCusto))
              FROM Produto p
             WHERE p.estabelecimento.id IN :ids AND p.ativo = true
               AND p.situacaoValidade <> com.ursia.tavalendo.modules.produto.model.SituacaoValidade.OK
             GROUP BY p.estabelecimento.id
            """)
    List<ValorEmRiscoLojaDTO> somarValorEmRiscoPorEstabelecimento(@Param("ids") Collection<Long> ids);

    /**
     * Última alteração em produtos de cada loja, inclusive os já baixados (uma baixa atualiza o
     * produto). Serve ao painel do ADMIN para apontar lojas sem uso recente.
     */
    @Query("""
            SELECT new com.ursia.tavalendo.modules.produto.dto.UltimaAtividadeLojaDTO(
                       p.estabelecimento.id, MAX(p.atualizadoEm))
              FROM Produto p
             WHERE p.estabelecimento.id IN :ids
             GROUP BY p.estabelecimento.id
            """)
    List<UltimaAtividadeLojaDTO> buscarUltimaAtividadePorEstabelecimento(@Param("ids") Collection<Long> ids);

    /** Produtos ativos de várias lojas cuja situação não é a informada (alertas consolidados). */
    Page<Produto> findByEstabelecimentoIdInAndSituacaoValidadeNotAndAtivoTrue(
            Collection<Long> ids, SituacaoValidade situacaoValidade, Pageable pageable);

    /** Produto ativo equivalente (mesmo código, lote e validade) na loja, para somar estoque transferido. */
    Optional<Produto> findFirstByEstabelecimentoIdAndCodigoBarrasAndLoteAndDataValidadeAndAtivoTrue(
            Long estabelecimentoId, String codigoBarras, String lote, LocalDate dataValidade);

    /** Soma quantidade x preço de custo dos produtos ativos cuja situação não é a informada. */
    @Query("""
            SELECT SUM(p.quantidade * p.precoCusto)
              FROM Produto p
             WHERE p.estabelecimento.id = :estabelecimentoId
               AND p.ativo = true
               AND p.situacaoValidade <> :situacaoExcluida
            """)
    BigDecimal somarValorEmRisco(
            @Param("estabelecimentoId") Long estabelecimentoId,
            @Param("situacaoExcluida") SituacaoValidade situacaoExcluida);

    /**
     * Define a situação dos produtos ativos com validade em [inicio, fim] (inclusive).
     * Os dois limites são obrigatórios: parâmetro nulo em "? IS NULL" não tem tipo no PostgreSQL.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Produto p
               SET p.situacaoValidade = :situacao
             WHERE p.ativo = true
               AND p.situacaoValidade <> :situacao
               AND p.dataValidade >= :inicio
               AND p.dataValidade <= :fim
            """)
    int atualizarSituacaoPorFaixa(
            @Param("situacao") SituacaoValidade situacao,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );
}