package com.ursia.tavalendo.modules.usuario.dto;

import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * DTO de entrada para o ADMIN suspender ou reativar a assinatura de um estabelecimento.
 *
 * @param venceEm data em que a mensalidade paga vence (informativa; a suspensão continua manual)
 */
public record AtualizarAssinaturaRequestDTO(
        @NotNull(message = "A situação da assinatura é obrigatória.")
        SituacaoAssinatura situacao,

        LocalDate venceEm
) {
}
