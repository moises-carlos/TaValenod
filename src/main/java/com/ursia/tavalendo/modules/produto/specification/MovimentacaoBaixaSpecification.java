package com.ursia.tavalendo.modules.produto.specification;

import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

/**
 * Specifications para filtrar o histórico de baixas, sempre isolado por estabelecimento.
 */
public final class MovimentacaoBaixaSpecification {

    private MovimentacaoBaixaSpecification() {
    }

    public static Specification<MovimentacaoBaixa> filtrar(
            Long estabelecimentoId,
            MotivoBaixa motivo,
            LocalDate inicio,
            LocalDate fim
    ) {
        return (root, query, cb) -> {
            var predicados = cb.equal(root.get("estabelecimentoId"), estabelecimentoId);

            if (motivo != null) {
                predicados = cb.and(predicados, cb.equal(root.get("motivo"), motivo));
            }
            if (inicio != null) {
                predicados = cb.and(predicados, cb.greaterThanOrEqualTo(root.get("dataBaixa"), inicio));
            }
            if (fim != null) {
                predicados = cb.and(predicados, cb.lessThanOrEqualTo(root.get("dataBaixa"), fim));
            }
            return predicados;
        };
    }
}
