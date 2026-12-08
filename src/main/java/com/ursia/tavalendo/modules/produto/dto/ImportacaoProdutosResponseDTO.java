package com.ursia.tavalendo.modules.produto.dto;

import java.util.List;

/**
 * Resultado da importação de produtos por CSV. É tudo ou nada: com qualquer linha inválida,
 * {@code importados} é 0 e {@code erros} lista cada linha a corrigir antes de reenviar.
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
