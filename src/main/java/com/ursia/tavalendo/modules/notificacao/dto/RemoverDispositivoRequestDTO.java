package com.ursia.tavalendo.modules.notificacao.dto;

import jakarta.validation.constraints.NotBlank;

/** Remoção de um dispositivo (ex.: ao fazer logout no app). */
public record RemoverDispositivoRequestDTO(
        @NotBlank(message = "O token do dispositivo é obrigatório.")
        String tokenExpo
) {
}
