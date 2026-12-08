package com.ursia.tavalendo.modules.rede.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Pedido de transferência de produto entre duas lojas da mesma rede.
 * O produto de origem define a loja de origem; o destino deve ser outra loja da rede.
 */
public record TransferirProdutoRequestDTO(
        @NotNull(message = "O produto é obrigatório.")
        Long produtoId,

        @NotNull(message = "A loja de destino é obrigatória.")
        Long estabelecimentoDestinoId,

        @NotNull(message = "A quantidade é obrigatória.")
        @Positive(message = "A quantidade deve ser maior que zero.")
        Integer quantidade
) {
}
