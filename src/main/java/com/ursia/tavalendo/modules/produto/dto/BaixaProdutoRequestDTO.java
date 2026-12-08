package com.ursia.tavalendo.modules.produto.dto;

import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * DTO de entrada para dar baixa em um produto.
 *
 * @param quantidade unidades baixadas; se omitida, baixa todo o estoque do produto
 */
public record BaixaProdutoRequestDTO(
        @NotNull(message = "O motivo da baixa é obrigatório.")
        MotivoBaixa motivo,

        @Positive(message = "A quantidade da baixa deve ser maior que zero.")
        Integer quantidade
) {
}
