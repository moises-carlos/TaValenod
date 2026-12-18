package com.ursia.tavalendo.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nova senha definida pelo ADMIN. As sessões abertas do usuário são encerradas. */
public record RedefinirSenhaRequestDTO(
        @NotBlank(message = "A nova senha é obrigatória.")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres.")
        String senha
) {
}
