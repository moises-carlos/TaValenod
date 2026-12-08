package com.ursia.tavalendo.modules.produto.model;

import com.ursia.tavalendo.core.base.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Registro de uma baixa (total ou parcial) de produto. Guarda um retrato do nome, categoria e
 * preços no momento da baixa, de modo que o histórico e o relatório de perdas não mudem se o
 * produto for editado depois. Quem executou a baixa fica em {@code criadoPor} (auditoria).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "movimentacoes_baixa")
public class MovimentacaoBaixa extends EntidadeBase<Long> {

    @Column(name = "estabelecimento_id", nullable = false)
    private Long estabelecimentoId;

    @Column(name = "produto_id", nullable = false)
    private Long produtoId;

    @Column(name = "produto_nome", nullable = false, length = 150)
    private String produtoNome;

    @Column(length = 80)
    private String categoria;

    @Column(nullable = false)
    private Integer quantidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MotivoBaixa motivo;

    @Column(name = "data_baixa", nullable = false)
    private LocalDate dataBaixa;

    @Column(name = "preco_custo_unitario", precision = 12, scale = 2)
    private BigDecimal precoCustoUnitario;

    @Column(name = "preco_venda_unitario", precision = 12, scale = 2)
    private BigDecimal precoVendaUnitario;
}
