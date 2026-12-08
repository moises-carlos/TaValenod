package com.ursia.tavalendo.config;

import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Job agendado que recalcula diariamente a situação de validade
 * de todos os produtos ativos, mantendo o banco sincronizado
 * com a data atual independente de quando o produto foi cadastrado.
 * Também roda quando a aplicação sobe: se a API estava fora à meia-noite,
 * os status não ficam defasados até o dia seguinte. O recálculo é idempotente,
 * e uma falha nele é registrada no log sem derrubar a aplicação.
 */
@Slf4j
@Component
public class RecalculoSituacaoJob {

    private final ProdutoRepository produtoRepository;
    private final Clock clock;
    private final long limiteCriticoDias;
    private final long limiteAtencaoDias;
    private final TransactionTemplate transacao;

    /** Limites das faixas abertas (vencidos e OK): datas extremas válidas no PostgreSQL. */
    static final LocalDate DATA_MINIMA = LocalDate.of(1, 1, 1);
    static final LocalDate DATA_MAXIMA = LocalDate.of(9999, 12, 31);

    public RecalculoSituacaoJob(
            ProdutoRepository produtoRepository,
            Clock clock,
            PlatformTransactionManager transactionManager,
            @Value("${tavalendo.validade.dias-critico:7}") long limiteCriticoDias,
            @Value("${tavalendo.validade.dias-atencao:30}") long limiteAtencaoDias
    ) {
        this.produtoRepository = produtoRepository;
        this.clock = clock;
        this.limiteCriticoDias = limiteCriticoDias;
        this.limiteAtencaoDias = limiteAtencaoDias;
        this.transacao = new TransactionTemplate(transactionManager);
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "America/Recife")
    @EventListener(ApplicationReadyEvent.class)
    public void recalcular() {
        try {
            transacao.executeWithoutResult(status -> executar());
        } catch (RuntimeException e) {
            log.error("Falha no recálculo de situação de validade", e);
        }
    }

    private void executar() {
        log.info("Iniciando recálculo de situação de validade...");
        LocalDate hoje = LocalDate.now(clock);

        int vencidos = produtoRepository.atualizarSituacaoPorFaixa(
                SituacaoValidade.VENCIDO,
                DATA_MINIMA,
                hoje.minusDays(1)
        );

        int criticos = produtoRepository.atualizarSituacaoPorFaixa(
                SituacaoValidade.CRITICO,
                hoje,
                hoje.plusDays(limiteCriticoDias)
        );

        int atencao = produtoRepository.atualizarSituacaoPorFaixa(
                SituacaoValidade.ATENCAO,
                hoje.plusDays(limiteCriticoDias + 1),
                hoje.plusDays(limiteAtencaoDias)
        );

        int ok = produtoRepository.atualizarSituacaoPorFaixa(
                SituacaoValidade.OK,
                hoje.plusDays(limiteAtencaoDias + 1),
                DATA_MAXIMA
        );

        log.info("Recálculo concluído — vencidos: {}, críticos: {}, atenção: {}, ok: {}",
                vencidos, criticos, atencao, ok);
    }
}