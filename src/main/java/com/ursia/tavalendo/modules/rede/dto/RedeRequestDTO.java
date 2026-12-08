package com.ursia.tavalendo.modules.rede.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados para criar uma rede de lojas. */
public record RedeRequestDTO(
        @NotBlank(message = "O nome da rede é obrigatório.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String nome
) {
}
