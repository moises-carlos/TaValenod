package com.ursia.tavalendo.modules.admin.dto;

import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.service.AnonimizacaoUsuarioService;

import java.time.LocalDateTime;

/**
 * Usuário na gestão do ADMIN, com a loja ou a rede pelo nome.
 *
 * @param anonimizado dados pessoais apagados (LGPD): não pode mais ser reativado
 */
public record AdminUsuarioResponseDTO(
        Long id,
        String nome,
        String email,
        Role role,
        boolean ativo,
        boolean anonimizado,
        Long estabelecimentoId,
        String estabelecimentoNome,
        Long redeId,
        String redeNome,
        LocalDateTime criadoEm,
        LocalDateTime atualizadoEm
) {

    public static AdminUsuarioResponseDTO de(Usuario u) {
        return new AdminUsuarioResponseDTO(
                u.getId(), u.getNome(), u.getEmail(), u.getRole(), Boolean.TRUE.equals(u.getAtivo()),
                u.getEmail() != null && u.getEmail().endsWith(AnonimizacaoUsuarioService.DOMINIO_ANONIMO),
                u.getEstabelecimento() != null ? u.getEstabelecimento().getId() : null,
                u.getEstabelecimento() != null ? u.getEstabelecimento().getNome() : null,
                u.getRede() != null ? u.getRede().getId() : null,
                u.getRede() != null ? u.getRede().getNome() : null,
                u.getCriadoEm(), u.getAtualizadoEm());
    }
}
