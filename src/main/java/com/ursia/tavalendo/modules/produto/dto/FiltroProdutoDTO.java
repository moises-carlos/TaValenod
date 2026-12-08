package com.ursia.tavalendo.modules.produto.dto;

import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;

import java.time.LocalDate;
import java.util.List;

/**
 * Filtros da busca paginada de produtos ({@code GET /produtos/buscar}). Todos opcionais e combináveis.
 *
 * @param nome       parte do nome (sem diferenciar maiúsculas)
 * @param termo      texto livre: casa com nome, categoria, lote ou código de barras
 * @param categorias categorias exatas (sem diferenciar maiúsculas); qualquer uma delas
 * @param situacoes  situações de validade; qualquer uma delas
 * @param inicio     validade a partir de (inclusive)
 * @param fim        validade até (inclusive)
 */
public record FiltroProdutoDTO(
        String nome,
        String termo,
        List<String> categorias,
        List<SituacaoValidade> situacoes,
        LocalDate inicio,
        LocalDate fim
) {
}
