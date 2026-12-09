package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.modules.admin.dto.AdminPainelResponseDTO;
import com.ursia.tavalendo.modules.admin.dto.AdminPainelResponseDTO.LojaPainelDTO;
import com.ursia.tavalendo.modules.admin.dto.AlertaAdminDTO;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Alertas para o próprio ADMIN, tirados do painel: assinaturas vencidas (ainda não suspensas),
 * assinaturas que vencem nos próximos dias e lojas paradas. Lojas suspensas não geram alerta: o
 * ADMIN já agiu sobre elas.
 */
@Service
@RequiredArgsConstructor
public class AdminAlertaService {

    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AdminPainelService adminPainelService;

    @Transactional(readOnly = true)
    public List<AlertaAdminDTO> listar() {
        AdminPainelResponseDTO painel = adminPainelService.montar(null, null);
        List<AlertaAdminDTO> alertas = new ArrayList<>();
        for (LojaPainelDTO l : painel.lojas()) {
            if (l.situacaoAssinatura() == SituacaoAssinatura.SUSPENSA) {
                continue;
            }
            Long dias = l.diasParaVencimento();
            if (dias != null && dias < 0) {
                alertas.add(new AlertaAdminDTO("ASSINATURA_VENCIDA", "ALTA", l.id(), l.nome(),
                        "Mensalidade vencida há " + (-dias) + (dias == -1 ? " dia" : " dias")
                                + " (" + l.assinaturaVenceEm().format(DATA_BR) + "). Confira o pagamento ou suspenda o acesso."));
            } else if (dias != null && dias <= AdminPainelService.DIAS_ASSINATURA_VENCENDO) {
                alertas.add(new AlertaAdminDTO("ASSINATURA_VENCENDO", "MEDIA", l.id(), l.nome(),
                        dias == 0 ? "Mensalidade vence hoje."
                                : "Mensalidade vence em " + dias + (dias == 1 ? " dia" : " dias")
                                + " (" + l.assinaturaVenceEm().format(DATA_BR) + ")."));
            }
            if (l.parada()) {
                alertas.add(new AlertaAdminDTO("LOJA_PARADA", "MEDIA", l.id(), l.nome(),
                        l.ultimaAtividade() == null
                                ? "Ainda não cadastrou nenhum produto."
                                : "Sem mexer nos produtos desde " + l.ultimaAtividade().format(DATA_BR)
                                + ". Vale um contato para ver se precisa de ajuda."));
            }
        }
        alertas.sort(Comparator.comparing((AlertaAdminDTO a) -> !"ALTA".equals(a.gravidade()))
                .thenComparing(AlertaAdminDTO::tipo).thenComparing(AlertaAdminDTO::estabelecimentoNome));
        return alertas;
    }
}
