package com.ursia.tavalendo.modules.rede.dto;

import com.ursia.tavalendo.modules.rede.model.Rede;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;

import java.util.List;

/** Rede e as lojas ativas que a compõem. */
public record RedeResponseDTO(Long id, String nome, List<LojaResumoDTO> estabelecimentos) {

    public record LojaResumoDTO(Long id, String nome) {
    }

    public static RedeResponseDTO deEntidade(Rede rede, List<Estabelecimento> lojas) {
        return new RedeResponseDTO(rede.getId(), rede.getNome(),
                lojas.stream().map(l -> new LojaResumoDTO(l.getId(), l.getNome())).toList());
    }
}
