package com.ursia.tavalendo.modules.produto.dto;

import java.util.List;

/**
 * Resultado da importação de produtos por CSV: linhas válidas são gravadas e as inválidas
 * são listadas com o motivo, sem impedir as demais.
 */
public record ImportacaoProdutosResponseDTO(
        int totalLinhas,
        int importados,
        List<ErroLinha> erros
) {
    /** @param linha número da linha no arquivo (o cabeçalho é a linha 1) */
    public record ErroLinha(int linha, String mensagem) {
    }
}
