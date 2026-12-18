package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.core.utils.CsvUtil;
import com.ursia.tavalendo.modules.admin.dto.AdminPainelResponseDTO;
import com.ursia.tavalendo.modules.admin.dto.AdminPainelResponseDTO.LojaPainelDTO;
import com.ursia.tavalendo.modules.produto.dto.FiltroProdutoDTO;
import com.ursia.tavalendo.modules.produto.dto.MovimentacaoBaixaResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoResponseDTO;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.service.MovimentacaoBaixaService;
import com.ursia.tavalendo.modules.produto.service.ProdutoService;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Exportação em CSV (abre direto no Excel) para o ADMIN: lojas com os números do painel, produtos de
 * uma loja e baixas de uma loja num período.
 */
@Service
@RequiredArgsConstructor
public class AdminExportacaoService {

    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int PERIODO_PADRAO_DIAS = 30;

    private final AdminPainelService adminPainelService;
    private final AdminLojaService adminLojaService;
    private final ProdutoService produtoService;
    private final MovimentacaoBaixaService movimentacaoBaixaService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public byte[] lojas(LocalDate inicio, LocalDate fim) {
        AdminPainelResponseDTO painel = adminPainelService.montar(inicio, fim);
        String periodo = painel.inicioPerdas().format(DATA_BR) + " a "
                + (fim != null ? fim : painel.referencia()).format(DATA_BR);
        List<List<String>> linhas = new ArrayList<>();
        for (LojaPainelDTO l : painel.lojas()) {
            linhas.add(List.of(
                    CsvUtil.texto(l.nome()),
                    l.cnpj(),
                    assinatura(l),
                    l.assinaturaVenceEm() == null ? "" : l.assinaturaVenceEm().format(DATA_BR),
                    String.valueOf(l.validade().totalProdutos()),
                    String.valueOf(l.validade().atencao()),
                    String.valueOf(l.validade().critico()),
                    String.valueOf(l.validade().vencidos()),
                    CsvUtil.decimal(l.validade().valorEmRisco()),
                    String.valueOf(l.unidadesDescartadas()),
                    CsvUtil.decimal(l.valorPerdido()),
                    l.ultimaAtividade() == null ? "nunca" : l.ultimaAtividade().format(DATA_HORA_BR)));
        }
        return CsvUtil.montar(List.of("Loja", "CNPJ", "Assinatura", "Vencimento", "Produtos", "Em atenção",
                "Críticos", "Vencidos", "Valor em risco (R$)", "Unidades descartadas (" + periodo + ")",
                "Valor perdido (R$)", "Última atividade"), linhas);
    }

    @Transactional(readOnly = true)
    public byte[] produtos(Long estabelecimentoId, List<SituacaoValidade> situacao) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        List<ProdutoResponseDTO> produtos = produtoService.buscar(lojaId,
                new FiltroProdutoDTO(null, null, null, situacao, null, null),
                Pageable.unpaged(Sort.by("dataValidade", "nome"))).getContent();
        List<List<String>> linhas = new ArrayList<>();
        for (ProdutoResponseDTO p : produtos) {
            linhas.add(List.of(
                    CsvUtil.texto(p.nome()),
                    CsvUtil.texto(p.categoria()),
                    CsvUtil.texto(p.codigoBarras()),
                    CsvUtil.texto(p.lote()),
                    String.valueOf(p.quantidade()),
                    p.dataValidade().format(DATA_BR),
                    String.valueOf(p.diasRestantes()),
                    situacao(p.situacaoValidade()),
                    CsvUtil.decimal(p.precoCusto()),
                    CsvUtil.decimal(p.precoVenda())));
        }
        return CsvUtil.montar(List.of("Produto", "Categoria", "Código de barras", "Lote", "Quantidade", "Validade",
                "Dias restantes", "Situação", "Preço de custo (R$)", "Preço de venda (R$)"), linhas);
    }

    @Transactional(readOnly = true)
    public byte[] baixas(Long estabelecimentoId, LocalDate inicio, LocalDate fim) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        LocalDate ate = fim != null ? fim : LocalDate.now(clock);
        LocalDate de = inicio != null ? inicio : ate.minusDays(PERIODO_PADRAO_DIAS);
        List<MovimentacaoBaixaResponseDTO> baixas = movimentacaoBaixaService.buscarHistorico(lojaId, null, de, ate,
                Pageable.unpaged(Sort.by(Sort.Direction.DESC, "dataBaixa"))).getContent();
        List<List<String>> linhas = new ArrayList<>();
        for (MovimentacaoBaixaResponseDTO b : baixas) {
            linhas.add(List.of(
                    b.dataBaixa().format(DATA_BR),
                    CsvUtil.texto(b.produtoNome()),
                    CsvUtil.texto(b.categoria()),
                    b.motivo().name(),
                    String.valueOf(b.quantidade()),
                    CsvUtil.decimal(b.precoCustoUnitario()),
                    CsvUtil.decimal(b.valorCusto()),
                    CsvUtil.texto(b.registradoPor())));
        }
        return CsvUtil.montar(List.of("Data", "Produto", "Categoria", "Motivo", "Quantidade",
                "Custo unitário (R$)", "Custo total (R$)", "Registrado por"), linhas);
    }

    private static String assinatura(LojaPainelDTO l) {
        if (l.situacaoAssinatura() == SituacaoAssinatura.SUSPENSA) return "Suspensa";
        if (l.diasParaVencimento() != null && l.diasParaVencimento() < 0) return "Vencida";
        return "Ativa";
    }

    private static String situacao(SituacaoValidade s) {
        return switch (s) {
            case OK -> "OK";
            case ATENCAO -> "Atenção";
            case CRITICO -> "Crítico";
            case VENCIDO -> "Vencido";
        };
    }
}
