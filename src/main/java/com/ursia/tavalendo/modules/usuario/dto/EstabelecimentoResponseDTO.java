package com.ursia.tavalendo.modules.usuario.dto;

import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record EstabelecimentoResponseDTO(
        Long id,
        String nome,
        String cnpj,
        String telefone,
        String endereco,
        boolean ativo,
        LocalDateTime criadoEm,
        Long redeId,
        SituacaoAssinatura situacaoAssinatura,
        LocalDate assinaturaVenceEm
) {
    public static EstabelecimentoResponseDTO deEntidade(Estabelecimento estabelecimento) {
        return new EstabelecimentoResponseDTO(
                estabelecimento.getId(),
                estabelecimento.getNome(),
                estabelecimento.getCnpj(),
                estabelecimento.getTelefone(),
                estabelecimento.getEndereco(),
                estabelecimento.getAtivo(),
                estabelecimento.getCriadoEm(),
                estabelecimento.getRede() != null ? estabelecimento.getRede().getId() : null,
                estabelecimento.getSituacaoAssinatura(),
                estabelecimento.getAssinaturaVenceEm()
        );
    }
}
