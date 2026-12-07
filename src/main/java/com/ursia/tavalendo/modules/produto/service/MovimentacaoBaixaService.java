package com.ursia.tavalendo.modules.produto.service;

import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.produto.dto.BaixaProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.MovimentacaoBaixaResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.RelatorioPerdasResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoCategoriaPerdaDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoMotivoDTO;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.produto.specification.MovimentacaoBaixaSpecification;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Regras de baixa de produtos (total ou parcial), histórico de baixas e relatório de perdas.
 * Tudo é isolado pelo estabelecimento do usuário autenticado.
 */
@Service
@RequiredArgsConstructor
public class MovimentacaoBaixaService {

    private static final int PERIODO_PADRAO_RELATORIO_DIAS = 30;

    private final ProdutoService produtoService;
    private final ProdutoRepository produtoRepository;
    private final MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    private final UsuarioAutenticado usuarioAutenticado;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    /**
     * Registra a baixa de uma quantidade do produto (todo o estoque se a quantidade for omitida).
     * O produto só é desativado quando o estoque chega a zero.
     */
    @Transactional
    public void darBaixa(Long produtoId, BaixaProdutoRequestDTO dto) {
        Produto produto = produtoService.buscarProdutoAtivoDaLoja(produtoId);

        int estoque = produto.getQuantidade();
        int quantidade = dto.quantidade() != null ? dto.quantidade() : estoque;
        if (quantidade > estoque) {
            throw new RegraNegocioException(
                    "A quantidade da baixa (" + quantidade + ") é maior que o estoque disponível (" + estoque + ").");
        }

        registrarBaixa(produto, dto.motivo(), quantidade);
    }

    /**
     * Registra a movimentação e atualiza o estoque do produto; desativa o produto quando zera.
     * Quem chama é responsável por já ter validado que o usuário pode agir sobre este produto
     * (loja do usuário, ou loja da rede do GERENTE_REDE) e que a quantidade cabe no estoque.
     */
    public void registrarBaixa(Produto produto, MotivoBaixa motivo, int quantidade) {
        int estoque = produto.getQuantidade();
        if (quantidade > estoque) {
            throw new RegraNegocioException(
                    "A quantidade da baixa (" + quantidade + ") é maior que o estoque disponível (" + estoque + ").");
        }
        meterRegistry.counter("tavalendo.baixas", "motivo", motivo.name()).increment(quantidade);
        LocalDate hoje = LocalDate.now(clock);
        movimentacaoBaixaRepository.save(MovimentacaoBaixa.builder()
                .estabelecimentoId(produto.getEstabelecimento().getId())
                .produtoId(produto.getId())
                .produtoNome(produto.getNome())
                .categoria(produto.getCategoria())
                .quantidade(quantidade)
                .motivo(motivo)
                .dataBaixa(hoje)
                .precoCustoUnitario(produto.getPrecoCusto())
                .precoVendaUnitario(produto.getPrecoVenda())
                .build());

        produto.setQuantidade(estoque - quantidade);
        if (produto.getQuantidade() == 0) {
            produto.setMotivoBaixa(motivo);
            produto.setDataBaixa(hoje);
            produto.setAtivo(false);
        }
        produtoRepository.save(produto);
    }

    @Transactional(readOnly = true)
    public Page<MovimentacaoBaixaResponseDTO> buscarHistorico(
            MotivoBaixa motivo, LocalDate inicio, LocalDate fim, Pageable pageable
    ) {
        Long estabelecimentoId = usuarioAutenticado.getEstabelecimentoId();
        return movimentacaoBaixaRepository
                .findAll(MovimentacaoBaixaSpecification.filtrar(estabelecimentoId, motivo, inicio, fim), pageable)
                .map(MovimentacaoBaixaResponseDTO::deEntidade);
    }

    /**
     * Gera o relatório de perdas do período (padrão: últimos 30 dias até hoje).
     * O valor perdido considera apenas produtos DESCARTADOS, a preço de custo.
     */
    @Transactional(readOnly = true)
    public RelatorioPerdasResponseDTO gerarRelatorioPerdas(LocalDate inicio, LocalDate fim) {
        Long estabelecimentoId = usuarioAutenticado.getEstabelecimentoId();

        LocalDate fimEfetivo = fim != null ? fim : LocalDate.now(clock);
        LocalDate inicioEfetivo = inicio != null ? inicio : fimEfetivo.minusDays(PERIODO_PADRAO_RELATORIO_DIAS);
        if (inicioEfetivo.isAfter(fimEfetivo)) {
            throw new RegraNegocioException("A data inicial não pode ser posterior à data final.");
        }

        List<ResumoMotivoDTO> porMotivo =
                movimentacaoBaixaRepository.resumirPorMotivo(estabelecimentoId, inicioEfetivo, fimEfetivo);
        List<ResumoCategoriaPerdaDTO> porCategoria =
                movimentacaoBaixaRepository.resumirPerdasPorCategoria(estabelecimentoId, inicioEfetivo, fimEfetivo);
        long semCusto =
                movimentacaoBaixaRepository.somarDescartadasSemCusto(estabelecimentoId, inicioEfetivo, fimEfetivo);

        BigDecimal valorPerdido = porMotivo.stream()
                .filter(r -> r.motivo() == MotivoBaixa.DESCARTADO)
                .map(ResumoMotivoDTO::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new RelatorioPerdasResponseDTO(
                inicioEfetivo, fimEfetivo, valorPerdido, semCusto, porMotivo, porCategoria);
    }
}
