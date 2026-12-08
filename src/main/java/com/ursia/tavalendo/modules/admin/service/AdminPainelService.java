package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.admin.dto.AdminPainelResponseDTO;
import com.ursia.tavalendo.modules.admin.dto.AdminPainelResponseDTO.LojaPainelDTO;
import com.ursia.tavalendo.modules.produto.dto.ContagemSituacaoDTO;
import com.ursia.tavalendo.modules.produto.dto.DashboardResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoLojaPerdaDTO;
import com.ursia.tavalendo.modules.produto.dto.UltimaAtividadeLojaDTO;
import com.ursia.tavalendo.modules.produto.dto.ValorEmRiscoLojaDTO;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Monta o painel geral do ADMIN com consultas agregadas sobre todas as lojas ativas
 * (uma consulta por indicador, não uma por loja).
 */
@Service
public class AdminPainelService {

    private static final int PERIODO_PADRAO_PERDAS_DIAS = 30;
    /** Assinatura que vence em até estes dias entra em "vencendo". */
    static final int DIAS_ASSINATURA_VENCENDO = 7;

    private final EstabelecimentoRepository estabelecimentoRepository;
    private final ProdutoRepository produtoRepository;
    private final MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    private final Clock clock;
    private final int diasLojaParada;

    public AdminPainelService(
            EstabelecimentoRepository estabelecimentoRepository,
            ProdutoRepository produtoRepository,
            MovimentacaoBaixaRepository movimentacaoBaixaRepository,
            Clock clock,
            @Value("${tavalendo.admin.dias-loja-parada:7}") int diasLojaParada
    ) {
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.produtoRepository = produtoRepository;
        this.movimentacaoBaixaRepository = movimentacaoBaixaRepository;
        this.clock = clock;
        this.diasLojaParada = diasLojaParada;
    }

    @Transactional(readOnly = true)
    public AdminPainelResponseDTO montar(LocalDate inicioPerdas, LocalDate fimPerdas) {
        LocalDate hoje = LocalDate.now(clock);
        LocalDate fim = fimPerdas != null ? fimPerdas : hoje;
        LocalDate inicio = inicioPerdas != null ? inicioPerdas : fim.minusDays(PERIODO_PADRAO_PERDAS_DIAS);
        if (inicio.isAfter(fim)) {
            throw new RegraNegocioException("A data inicial não pode ser posterior à data final.");
        }

        List<Estabelecimento> lojas = estabelecimentoRepository.findByAtivoTrueOrderByNomeAsc();
        List<Long> ids = lojas.stream().map(Estabelecimento::getId).toList();

        Map<Long, Map<SituacaoValidade, Long>> contagens = new HashMap<>();
        Map<Long, BigDecimal> riscos = Map.of();
        Map<Long, ResumoLojaPerdaDTO> perdas = Map.of();
        Map<Long, LocalDateTime> atividades = Map.of();
        if (!ids.isEmpty()) {
            for (ContagemSituacaoDTO c : produtoRepository.contarPorEstabelecimentoESituacao(ids)) {
                contagens.computeIfAbsent(c.estabelecimentoId(), k -> new HashMap<>()).put(c.situacao(), c.total());
            }
            riscos = produtoRepository.somarValorEmRiscoPorEstabelecimento(ids).stream()
                    .filter(r -> r.valor() != null)
                    .collect(Collectors.toMap(ValorEmRiscoLojaDTO::estabelecimentoId, ValorEmRiscoLojaDTO::valor));
            perdas = movimentacaoBaixaRepository.resumirPerdasPorLoja(ids, inicio, fim).stream()
                    .collect(Collectors.toMap(ResumoLojaPerdaDTO::estabelecimentoId, Function.identity()));
            atividades = produtoRepository.buscarUltimaAtividadePorEstabelecimento(ids).stream()
                    .filter(a -> a.ultimaAtividade() != null)
                    .collect(Collectors.toMap(UltimaAtividadeLojaDTO::estabelecimentoId,
                            UltimaAtividadeLojaDTO::ultimaAtividade));
        }

        LocalDateTime limiteParada = hoje.minusDays(diasLojaParada).atStartOfDay();
        List<LojaPainelDTO> porLoja = new ArrayList<>();
        long total = 0, ok = 0, atencao = 0, critico = 0, vencidos = 0, unidades = 0;
        long assAtivas = 0, assVencidas = 0, assSuspensas = 0, assVencendo = 0, paradas = 0;
        BigDecimal risco = BigDecimal.ZERO;
        BigDecimal perdido = BigDecimal.ZERO;

        for (Estabelecimento loja : lojas) {
            Map<SituacaoValidade, Long> c = contagens.getOrDefault(loja.getId(), Map.of());
            long lOk = c.getOrDefault(SituacaoValidade.OK, 0L);
            long lAtencao = c.getOrDefault(SituacaoValidade.ATENCAO, 0L);
            long lCritico = c.getOrDefault(SituacaoValidade.CRITICO, 0L);
            long lVencidos = c.getOrDefault(SituacaoValidade.VENCIDO, 0L);
            long lTotal = lOk + lAtencao + lCritico + lVencidos;
            BigDecimal lRisco = riscos.getOrDefault(loja.getId(), BigDecimal.ZERO);

            ResumoLojaPerdaDTO p = perdas.get(loja.getId());
            long lUnidades = p != null && p.quantidade() != null ? p.quantidade() : 0L;
            BigDecimal lPerdido = p != null && p.valor() != null ? p.valor() : BigDecimal.ZERO;

            LocalDateTime ultima = atividades.get(loja.getId());
            boolean parada = ultima == null || ultima.isBefore(limiteParada);

            Long dias = loja.getAssinaturaVenceEm() == null ? null
                    : ChronoUnit.DAYS.between(hoje, loja.getAssinaturaVenceEm());
            if (loja.getSituacaoAssinatura() == SituacaoAssinatura.SUSPENSA) {
                assSuspensas++;
            } else if (dias != null && dias < 0) {
                assVencidas++;
            } else {
                assAtivas++;
                if (dias != null && dias <= DIAS_ASSINATURA_VENCENDO) assVencendo++;
            }
            if (parada) paradas++;

            porLoja.add(new LojaPainelDTO(loja.getId(), loja.getNome(), loja.getCnpj(),
                    loja.getSituacaoAssinatura(), loja.getAssinaturaVenceEm(), dias,
                    new DashboardResponseDTO(lTotal, lOk, lAtencao, lCritico, lVencidos, lRisco),
                    lUnidades, lPerdido, ultima, parada));

            total += lTotal;
            ok += lOk;
            atencao += lAtencao;
            critico += lCritico;
            vencidos += lVencidos;
            risco = risco.add(lRisco);
            unidades += lUnidades;
            perdido = perdido.add(lPerdido);
        }

        return new AdminPainelResponseDTO(hoje, inicio, diasLojaParada, lojas.size(),
                assAtivas, assVencidas, assSuspensas, assVencendo, paradas,
                new DashboardResponseDTO(total, ok, atencao, critico, vencidos, risco),
                unidades, perdido, porLoja);
    }
}
