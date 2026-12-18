package com.ursia.tavalendo.modules.produto.dto;

import java.time.LocalDateTime;

/** Data da última alteração em produtos de uma loja. */
public record UltimaAtividadeLojaDTO(Long estabelecimentoId, LocalDateTime ultimaAtividade) {
}
