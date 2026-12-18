package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Monta o resumo diário de validade de um estabelecimento: contagens por situação, os produtos
 * mais urgentes e o valor em risco. Retorna vazio quando não há nada a avisar.
 */
@Service
@RequiredArgsConstructor
public class ResumoDiarioService {

    /**
     * @param tituloPush título curto da notificação push
     * @param corpoPush  corpo curto da notificação push
     * @param texto      texto completo (Telegram)
     * @param dados      dados extras enviados junto do push, para o app navegar até a tela de alertas
     */
    public record Resumo(String tituloPush, String corpoPush, String texto, Map<String, Object> dados) {
    }

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final ProdutoRepository produtoRepository;

    @Value("${tavalendo.notificacao.resumo.max-itens:5}")
    private int maxItens;

    /**
     * Monta o resumo com prazos contados a partir de {@code referencia}, o dia que o job está
     * processando, para que o texto fique coerente com o instante informado a ele.
     */
    @Transactional(readOnly = true)
    public Optional<Resumo> montar(Estabelecimento estabelecimento, boolean incluirAtencao, LocalDate referencia) {
        Long id = estabelecimento.getId();
        long vencidos = produtoRepository.countByEstabelecimentoIdAndSituacaoValidadeAndAtivoTrue(id, SituacaoValidade.VENCIDO);
        long criticos = produtoRepository.countByEstabelecimentoIdAndSituacaoValidadeAndAtivoTrue(id, SituacaoValidade.CRITICO);
        long atencao = incluirAtencao
                ? produtoRepository.countByEstabelecimentoIdAndSituacaoValidadeAndAtivoTrue(id, SituacaoValidade.ATENCAO)
                : 0;

        long total = vencidos + criticos + atencao;
        if (total == 0) {
            return Optional.empty();
        }

        List<SituacaoValidade> situacoes = new ArrayList<>(List.of(SituacaoValidade.VENCIDO, SituacaoValidade.CRITICO));
        if (incluirAtencao) {
            situacoes.add(SituacaoValidade.ATENCAO);
        }
        List<Produto> urgentes = produtoRepository
                .findByEstabelecimentoIdAndSituacaoValidadeInAndAtivoTrueOrderByDataValidadeAsc(
                        id, situacoes, PageRequest.of(0, Math.max(1, maxItens)));
        BigDecimal valorEmRisco = produtoRepository.somarValorEmRisco(id, SituacaoValidade.OK);

        List<String> partes = new ArrayList<>();
        if (vencidos > 0) partes.add(vencidos + (vencidos == 1 ? " vencido" : " vencidos"));
        if (criticos > 0) partes.add(criticos + (criticos == 1 ? " crítico" : " críticos"));
        if (atencao > 0) partes.add(atencao + " em atenção");
        String resumoContagem = String.join(", ", partes);

        String risco = valorEmRisco != null && valorEmRisco.signum() > 0
                ? " • " + NumberFormat.getCurrencyInstance(PT_BR).format(valorEmRisco) + " em risco"
                : "";

        StringBuilder texto = new StringBuilder("TaValendo - " + estabelecimento.getNome() + "\n")
                .append(resumoContagem).append(risco).append("\n\nMais urgentes:");
        for (Produto p : urgentes) {
            texto.append("\n• ").append(p.getNome()).append(" (").append(p.getQuantidade()).append(" un) - ")
                    .append(descreverPrazo(ChronoUnit.DAYS.between(referencia, p.getDataValidade())));
        }
        if (total > urgentes.size()) {
            texto.append("\n… e mais ").append(total - urgentes.size()).append(" no app.");
        }

        String titulo = total == 1 ? "1 produto precisa de atenção" : total + " produtos precisam de atenção";
        return Optional.of(new Resumo(
                titulo,
                resumoContagem + risco,
                texto.toString(),
                Map.of("tipo", "resumo_diario", "vencidos", vencidos, "criticos", criticos, "atencao", atencao)));
    }

    /** Prazo em texto curto ("vence amanhã", "vencido há 2 dias"). Também usado nas notificações do ADMIN. */
    static String descreverPrazo(long dias) {
        if (dias < 0) return "vencido há " + (-dias) + (dias == -1 ? " dia" : " dias");
        if (dias == 0) return "vence hoje";
        if (dias == 1) return "vence amanhã";
        return "vence em " + dias + " dias";
    }
}
