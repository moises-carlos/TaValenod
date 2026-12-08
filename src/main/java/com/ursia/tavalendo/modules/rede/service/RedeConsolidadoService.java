package com.ursia.tavalendo.modules.rede.service;

import com.ursia.tavalendo.core.utils.CsvUtil;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.produto.dto.ContagemSituacaoDTO;
import com.ursia.tavalendo.modules.produto.dto.DashboardResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoLojaPerdaDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoMotivoDTO;
import com.ursia.tavalendo.modules.produto.dto.ValorEmRiscoLojaDTO;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.rede.dto.AlertaRedeResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.DashboardRedeResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.DashboardRedeResponseDTO.LojaDashboardDTO;
import com.ursia.tavalendo.modules.rede.dto.RelatorioPerdasRedeResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.RelatorioPerdasRedeResponseDTO.PerdaLojaDTO;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Visões consolidadas da rede do GERENTE_REDE logado: dashboard, alertas e perdas, mais as
 * exportações em CSV. As lojas consideradas são sempre as ativas da rede do usuário.
 * Os dados são lidos com consultas agregadas por conjunto de lojas, sem uma consulta por loja.
 */
@Service
@RequiredArgsConstructor
public class RedeConsolidadoService {

    private static final int PERIODO_PADRAO_DIAS = 30;

    private final UsuarioAutenticado usuarioAutenticado;
    private final ProdutoRepository produtoRepository;
    private final MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public DashboardRedeResponseDTO dashboard() {
        List<Estabelecimento> lojas = usuarioAutenticado.getEstabelecimentosDaRede();
        Long redeId = usuarioAutenticado.getRedeId();
        String redeNome = usuarioAutenticado.get().getRede().getNome();
        if (lojas.isEmpty()) {
            return new DashboardRedeResponseDTO(redeId, redeNome, dashboardVazio(), List.of());
        }

        List<Long> ids = lojas.stream().map(Estabelecimento::getId).toList();
        Map<Long, Map<SituacaoValidade, Long>> contagens = new HashMap<>();
        for (ContagemSituacaoDTO c : produtoRepository.contarPorEstabelecimentoESituacao(ids)) {
            contagens.computeIfAbsent(c.estabelecimentoId(), k -> new HashMap<>()).put(c.situacao(), c.total());
        }
        Map<Long, BigDecimal> riscos = produtoRepository.somarValorEmRiscoPorEstabelecimento(ids).stream()
                .collect(Collectors.toMap(ValorEmRiscoLojaDTO::estabelecimentoId, ValorEmRiscoLojaDTO::valor));

        List<LojaDashboardDTO> porLoja = new ArrayList<>();
        long total = 0, ok = 0, atencao = 0, critico = 0, vencidos = 0;
        BigDecimal risco = BigDecimal.ZERO;
        for (Estabelecimento loja : lojas) {
            Map<SituacaoValidade, Long> c = contagens.getOrDefault(loja.getId(), Map.of());
            long lOk = c.getOrDefault(SituacaoValidade.OK, 0L);
            long lAtencao = c.getOrDefault(SituacaoValidade.ATENCAO, 0L);
            long lCritico = c.getOrDefault(SituacaoValidade.CRITICO, 0L);
            long lVencidos = c.getOrDefault(SituacaoValidade.VENCIDO, 0L);
            long lTotal = lOk + lAtencao + lCritico + lVencidos;
            BigDecimal lRisco = riscos.getOrDefault(loja.getId(), BigDecimal.ZERO);

            porLoja.add(new LojaDashboardDTO(loja.getId(), loja.getNome(),
                    new DashboardResponseDTO(lTotal, lOk, lAtencao, lCritico, lVencidos, lRisco)));
            total += lTotal;
            ok += lOk;
            atencao += lAtencao;
            critico += lCritico;
            vencidos += lVencidos;
            risco = risco.add(lRisco);
        }
        porLoja.sort((a, b) -> a.nome().compareToIgnoreCase(b.nome()));
        return new DashboardRedeResponseDTO(redeId, redeNome,
                new DashboardResponseDTO(total, ok, atencao, critico, vencidos, risco), porLoja);
    }

    @Transactional(readOnly = true)
    public Page<AlertaRedeResponseDTO> alertas(Pageable pageable) {
        List<Estabelecimento> lojas = usuarioAutenticado.getEstabelecimentosDaRede();
        if (lojas.isEmpty()) {
            return Page.empty(pageable);
        }
        Map<Long, String> nomes = lojas.stream().collect(Collectors.toMap(Estabelecimento::getId, Estabelecimento::getNome));
        return produtoRepository
                .findByEstabelecimentoIdInAndSituacaoValidadeNotAndAtivoTrue(
                        nomes.keySet(), SituacaoValidade.OK, pageable)
                .map(p -> new AlertaRedeResponseDTO(
                        p.getEstabelecimento().getId(),
                        nomes.get(p.getEstabelecimento().getId()),
                        ProdutoResponseDTO.deEntidade(p, clock)));
    }

    @Transactional(readOnly = true)
    public RelatorioPerdasRedeResponseDTO perdas(LocalDate inicio, LocalDate fim) {
        LocalDate fimEfetivo = fim != null ? fim : LocalDate.now(clock);
        LocalDate inicioEfetivo = inicio != null ? inicio : fimEfetivo.minusDays(PERIODO_PADRAO_DIAS);
        if (inicioEfetivo.isAfter(fimEfetivo)) {
            throw new RegraNegocioException("A data inicial não pode ser posterior à data final.");
        }

        List<Estabelecimento> lojas = usuarioAutenticado.getEstabelecimentosDaRede();
        if (lojas.isEmpty()) {
            return new RelatorioPerdasRedeResponseDTO(inicioEfetivo, fimEfetivo, BigDecimal.ZERO, 0, 0, List.of(), List.of());
        }
        List<Long> ids = lojas.stream().map(Estabelecimento::getId).toList();
        Map<Long, ResumoLojaPerdaDTO> perdas = movimentacaoBaixaRepository
                .resumirPerdasPorLoja(ids, inicioEfetivo, fimEfetivo).stream()
                .collect(Collectors.toMap(ResumoLojaPerdaDTO::estabelecimentoId, Function.identity()));

        List<PerdaLojaDTO> porLoja = lojas.stream()
                .map(l -> {
                    ResumoLojaPerdaDTO p = perdas.get(l.getId());
                    return new PerdaLojaDTO(l.getId(), l.getNome(),
                            p != null ? p.quantidade() : 0L, p != null ? p.valor() : BigDecimal.ZERO);
                })
                .sorted((a, b) -> b.valor().compareTo(a.valor()))
                .toList();

        List<ResumoMotivoDTO> porMotivo = movimentacaoBaixaRepository.resumirPorMotivoDeLojas(ids, inicioEfetivo, fimEfetivo);
        BigDecimal valorPerdido = porMotivo.stream()
                .filter(r -> r.motivo() == MotivoBaixa.DESCARTADO)
                .map(ResumoMotivoDTO::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long unidades = porLoja.stream().mapToLong(PerdaLojaDTO::quantidade).sum();
        long semCusto = movimentacaoBaixaRepository.somarDescartadasSemCustoDeLojas(ids, inicioEfetivo, fimEfetivo);

        return new RelatorioPerdasRedeResponseDTO(
                inicioEfetivo, fimEfetivo, valorPerdido, unidades, semCusto, porLoja, porMotivo);
    }

    /** CSV do dashboard: uma linha por loja mais o total da rede. */
    public byte[] exportarDashboardCsv() {
        DashboardRedeResponseDTO d = dashboard();
        List<List<String>> linhas = new ArrayList<>();
        for (LojaDashboardDTO l : d.lojas()) {
            linhas.add(linhaDashboard(CsvUtil.texto(l.nome()), l.dashboard()));
        }
        linhas.add(linhaDashboard("TOTAL DA REDE", d.consolidado()));
        return CsvUtil.montar(
                List.of("Loja", "Total de produtos", "OK", "Atenção", "Crítico", "Vencidos", "Valor em risco (R$)"), linhas);
    }

    /** CSV das perdas do período: uma linha por loja mais o total descartado. */
    public byte[] exportarPerdasCsv(LocalDate inicio, LocalDate fim) {
        RelatorioPerdasRedeResponseDTO r = perdas(inicio, fim);
        List<List<String>> linhas = new ArrayList<>();
        for (PerdaLojaDTO l : r.porLoja()) {
            linhas.add(List.of(CsvUtil.texto(l.nome()), String.valueOf(l.quantidade()), CsvUtil.decimal(l.valor())));
        }
        linhas.add(List.of("TOTAL DA REDE", String.valueOf(r.unidadesDescartadas()), CsvUtil.decimal(r.valorTotalPerdido())));
        return CsvUtil.montar(List.of("Loja", "Unidades descartadas", "Valor perdido (R$)"), linhas);
    }

    private List<String> linhaDashboard(String nome, DashboardResponseDTO d) {
        return List.of(nome, String.valueOf(d.totalProdutos()), String.valueOf(d.ok()), String.valueOf(d.atencao()),
                String.valueOf(d.critico()), String.valueOf(d.vencidos()), CsvUtil.decimal(d.valorEmRisco()));
    }

    private DashboardResponseDTO dashboardVazio() {
        return new DashboardResponseDTO(0, 0, 0, 0, 0, BigDecimal.ZERO);
    }

}
