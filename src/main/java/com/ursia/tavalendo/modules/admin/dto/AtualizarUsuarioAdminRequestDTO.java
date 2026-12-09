package com.ursia.tavalendo.modules.admin.dto;

import com.ursia.tavalendo.modules.usuario.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Edição de usuário pelo ADMIN: nome, perfil e a loja ou rede a que pertence.
 * Mudar perfil, loja ou rede encerra as sessões do usuário.
 */
public record AtualizarUsuarioAdminRequestDTO(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String nome,
        @NotNull(message = "O perfil é obrigatório.")
        Role role,
        Long estabelecimentoId,
        Long redeId
) {
}
