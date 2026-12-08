package com.ursia.tavalendo.modules.produto.specification;

import com.ursia.tavalendo.modules.produto.dto.FiltroProdutoDTO;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Specifications para filtragem dinâmica de produtos.
 * Combina estabelecimento, nome, termo livre, categorias, situações e período de vencimento
 * de forma independente, permitindo qualquer combinação de filtros.
 */
public final class ProdutoSpecification {

    private static final char ESCAPE = '\\';

    private ProdutoSpecification() {
    }

    /** Atalho com um único valor de categoria/situação (mantido para compatibilidade). */
    public static Specification<Produto> filtrar(
            Long estabelecimentoId,
            String nome,
            String categoria,
            SituacaoValidade situacao,
            LocalDate inicio,
            LocalDate fim
    ) {
        return filtrar(estabelecimentoId, new FiltroProdutoDTO(
                nome,
                null,
                categoria != null ? List.of(categoria) : null,
                situacao != null ? List.of(situacao) : null,
                inicio,
                fim));
    }

    public static Specification<Produto> filtrar(Long estabelecimentoId, FiltroProdutoDTO filtro) {
        return (root, query, cb) -> {
            Predicate predicados = cb.and(
                    cb.isTrue(root.get("ativo")),
                    cb.equal(root.get("estabelecimento").get("id"), estabelecimentoId));

            if (temTexto(filtro.nome())) {
                predicados = cb.and(predicados, contem(cb, root.get("nome"), filtro.nome()));
            }
            if (temTexto(filtro.termo())) {
                predicados = cb.and(predicados, cb.or(
                        contem(cb, root.get("nome"), filtro.termo()),
                        contem(cb, root.get("categoria"), filtro.termo()),
                        contem(cb, root.get("lote"), filtro.termo()),
                        contem(cb, root.get("codigoBarras"), filtro.termo())));
            }
            List<String> categorias = filtro.categorias() == null ? List.of()
                    : filtro.categorias().stream().filter(ProdutoSpecification::temTexto)
                        .map(c -> c.trim().toLowerCase(Locale.ROOT)).toList();
            if (!categorias.isEmpty()) {
                predicados = cb.and(predicados, cb.lower(root.get("categoria")).in(categorias));
            }
            if (filtro.situacoes() != null && !filtro.situacoes().isEmpty()) {
                predicados = cb.and(predicados, root.get("situacaoValidade").in(filtro.situacoes()));
            }
            if (filtro.inicio() != null) {
                predicados = cb.and(predicados,
                        cb.greaterThanOrEqualTo(root.get("dataValidade"), filtro.inicio()));
            }
            if (filtro.fim() != null) {
                predicados = cb.and(predicados,
                        cb.lessThanOrEqualTo(root.get("dataValidade"), filtro.fim()));
            }
            return predicados;
        };
    }

    private static boolean temTexto(String valor) {
        return valor != null && !valor.isBlank();
    }

    /** LIKE sem diferenciar maiúsculas; "%" e "_" digitados pelo usuário valem como texto. */
    private static Predicate contem(CriteriaBuilder cb, Expression<String> campo, String valor) {
        String escapado = valor.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return cb.like(cb.lower(campo), "%" + escapado + "%", ESCAPE);
    }
}
