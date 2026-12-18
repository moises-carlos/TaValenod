package com.ursia.tavalendo.modules.admin.dto;

import com.ursia.tavalendo.modules.usuario.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Criação de usuário pelo ADMIN em qualquer loja ou rede.
 *
 * @param estabelecimentoId obrigatório para GERENTE e OPERADOR
 * @param redeId            obrigatório para GERENTE_REDE
 */
public record CriarUsuarioAdminRequestDTO(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String nome,
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Formato de e-mail inválido.")
        String email,
        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres.")
        String senha,
        @NotNull(message = "O perfil é obrigatório.")
        Role role,
        Long estabelecimentoId,
        Long redeId
) {
}
