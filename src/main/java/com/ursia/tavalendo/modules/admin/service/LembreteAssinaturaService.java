package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.modules.admin.model.LembreteAssinatura;
import com.ursia.tavalendo.modules.admin.repository.LembreteAssinaturaRepository;
import com.ursia.tavalendo.modules.notificacao.model.CategoriaNotificacao;
import com.ursia.tavalendo.modules.notificacao.service.DisparoNotificacaoService;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Lembretes automáticos de cobrança para o GERENTE (categoria ASSINATURA): alguns dias antes do
 * vencimento, no dia, e depois de X dias de atraso. Cada loja recebe no máximo um lembrete por
 * etapa e vencimento; se a API ficou fora num dia, o lembrete da etapa sai no dia seguinte. Lojas
 * suspensas, desativadas ou sem vencimento informado ficam de fora.
 */
@Slf4j
@Service
public class LembreteAssinaturaService {

    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EstabelecimentoRepository estabelecimentoRepository;
    private final LembreteAssinaturaRepository lembreteRepository;
    private final DisparoNotificacaoService disparoService;
    private final Clock clock;
    private final int diasAntes;
    private final List<Integer> diasAtraso;

    public LembreteAssinaturaService(
            EstabelecimentoRepository estabelecimentoRepository,
            LembreteAssinaturaRepository lembreteRepository,
            DisparoNotificacaoService disparoService,
            Clock clock,
            @Value("${tavalendo.assinatura.lembrete.dias-antes:3}") int diasAntes,
            @Value("${tavalendo.assinatura.lembrete.dias-atraso:3,7}") String diasAtraso
    ) {
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.lembreteRepository = lembreteRepository;
        this.disparoService = disparoService;
        this.clock = clock;
        this.diasAntes = diasAntes;
        // Do maior atraso para o menor: com a API fora vários dias, sai só o lembrete mais recente.
        this.diasAtraso = Arrays.stream(diasAtraso.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).map(Integer::valueOf)
                .filter(d -> d > 0).distinct().sorted(Comparator.reverseOrder()).toList();
    }

    /** Uma etapa do lembrete: a chave gravada e o texto que vai para o gerente. */
    record Etapa(String chave, String titulo, String mensagem) {
    }

    /** Envia os lembretes devidos hoje. Retorna quantas lojas foram avisadas. */
    public int enviarLembretes() {
        LocalDate hoje = LocalDate.now(clock);
        int avisadas = 0;
        for (Estabelecimento loja : estabelecimentoRepository.findByAtivoTrueOrderByNomeAsc()) {
            if (loja.getSituacaoAssinatura() != SituacaoAssinatura.ATIVA || loja.getAssinaturaVenceEm() == null) {
                continue;
            }
            Optional<Etapa> etapa = etapaDoDia(loja.getAssinaturaVenceEm(), hoje);
            if (etapa.isEmpty()) {
                continue;
            }
            try {
                if (enviar(loja, etapa.get(), hoje)) {
                    avisadas++;
                }
            } catch (RuntimeException e) {
                // Uma loja com problema não impede as demais.
                log.error("Falha no lembrete de cobrança da loja {}: {}", loja.getId(), e.getClass().getSimpleName());
            }
        }
        return avisadas;
    }

    /** A etapa que vale hoje para o vencimento informado, se houver. */
    Optional<Etapa> etapaDoDia(LocalDate vencimento, LocalDate hoje) {
        long dias = ChronoUnit.DAYS.between(hoje, vencimento);
        String data = vencimento.format(DATA_BR);
        if (dias > 0 && dias <= diasAntes) {
            return Optional.of(new Etapa("ANTES", "Mensalidade vence em breve",
                    "A mensalidade do TaValendo vence em " + data + " (" + (dias == 1 ? "amanhã" : "em " + dias + " dias")
                            + "). Se o pagamento já foi feito, desconsidere este aviso."));
        }
        if (dias == 0) {
            return Optional.of(new Etapa("HOJE", "Mensalidade vence hoje",
                    "A mensalidade do TaValendo vence hoje (" + data + "). Se o pagamento já foi feito, desconsidere este aviso."));
        }
        long atraso = -dias;
        for (int limite : diasAtraso) {
            if (atraso >= limite) {
                return Optional.of(new Etapa("ATRASO_" + limite, "Mensalidade em atraso",
                        "A mensalidade do TaValendo venceu em " + data + " e está há " + atraso
                                + " dias em aberto. Regularize para evitar a suspensão do acesso da loja."
                                + " Se já pagou, fale com o suporte."));
            }
        }
        return Optional.empty();
    }

    /** Reserva a etapa (chave única) e envia. Retorna false se ela já tinha sido enviada. */
    private boolean enviar(Estabelecimento loja, Etapa etapa, LocalDate hoje) {
        if (lembreteRepository.existsByEstabelecimentoIdAndVencimentoAndEtapa(
                loja.getId(), loja.getAssinaturaVenceEm(), etapa.chave())) {
            return false;
        }
        LembreteAssinatura lembrete;
        try {
            lembrete = lembreteRepository.saveAndFlush(LembreteAssinatura.builder()
                    .estabelecimentoId(loja.getId()).vencimento(loja.getAssinaturaVenceEm()).etapa(etapa.chave())
                    .enviadoEm(LocalDateTime.now(clock)).build());
        } catch (DataIntegrityViolationException e) {
            return false; // outra instância já reservou
        }
        int destinatarios = disparoService.enviarAvisoDoSistema(loja.getId(), CategoriaNotificacao.ASSINATURA,
                etapa.titulo(), etapa.mensagem());
        lembrete.setDestinatarios(destinatarios);
        lembreteRepository.save(lembrete);
        log.info("Lembrete de cobrança {} enviado à loja {} ({} destinatário(s)).", etapa.chave(), loja.getId(), destinatarios);
        return true;
    }
}
