package com.ursia.tavalendo.modules.admin.dto;

import com.ursia.tavalendo.modules.admin.model.AcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;

import java.time.LocalDateTime;

public record AcaoAdminResponseDTO(
        Long id,
        Long usuarioId,
        String usuarioEmail,
        TipoAcaoAdmin acao,
        AlvoAcaoAdmin alvoTipo,
        Long alvoId,
        Long estabelecimentoId,
        String detalhes,
        LocalDateTime criadoEm
) {
    public static AcaoAdminResponseDTO deEntidade(AcaoAdmin a) {
        return new AcaoAdminResponseDTO(a.getId(), a.getUsuarioId(), a.getUsuarioEmail(), a.getAcao(),
                a.getAlvoTipo(), a.getAlvoId(), a.getEstabelecimentoId(), a.getDetalhes(), a.getCriadoEm());
    }
}
