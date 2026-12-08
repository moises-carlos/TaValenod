package com.ursia.tavalendo.modules.produto.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO de entrada (Request) para cadastro e atualização de produtos.
 * Contém anotações do Bean Validation para validar campos obrigatórios e quantidades positivas.
 */
public record ProdutoRequestDTO(
        @NotBlank(message = "O nome do produto é obrigatório.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String nome,

        @Size(max = 80, message = "A categoria deve ter no máximo 80 caracteres.")
        String categoria,

        @Size(max = 60, message = "O código de barras deve ter no máximo 60 caracteres.")
        String codigoBarras,

        @Size(max = 60, message = "O lote deve ter no máximo 60 caracteres.")
        String lote,

        @NotNull(message = "A quantidade é obrigatória.")
        @Positive(message = "A quantidade deve ser maior que zero.")
        Integer quantidade,

        @NotNull(message = "A data de validade é obrigatória.")
        LocalDate dataValidade,

        @DecimalMin(value = "0.00", message = "O preço de custo não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O preço de custo deve ter no máximo 2 casas decimais.")
        BigDecimal precoCusto,

        @DecimalMin(value = "0.00", message = "O preço de venda não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O preço de venda deve ter no máximo 2 casas decimais.")
        BigDecimal precoVenda
) {
}
