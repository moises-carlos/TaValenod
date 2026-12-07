package com.ursia.tavalendo.modules.rede.model;

import com.ursia.tavalendo.core.base.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Registro de uma transferência de produto entre duas lojas da mesma rede. Guarda os nomes das
 * lojas e do produto no momento da operação. Quem transferiu fica em {@code criadoPor}.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "transferencias_produto")
public class TransferenciaProduto extends EntidadeBase<Long> {

    @Column(name = "rede_id", nullable = false)
    private Long redeId;

    @Column(name = "estabelecimento_origem_id", nullable = false)
    private Long estabelecimentoOrigemId;

    @Column(name = "estabelecimento_origem_nome", nullable = false, length = 150)
    private String estabelecimentoOrigemNome;

    @Column(name = "estabelecimento_destino_id", nullable = false)
    private Long estabelecimentoDestinoId;

    @Column(name = "estabelecimento_destino_nome", nullable = false, length = 150)
    private String estabelecimentoDestinoNome;

    @Column(name = "produto_origem_id", nullable = false)
    private Long produtoOrigemId;

    @Column(name = "produto_destino_id", nullable = false)
    private Long produtoDestinoId;

    @Column(name = "produto_nome", nullable = false, length = 150)
    private String produtoNome;

    @Column(nullable = false)
    private Integer quantidade;

    @Column(name = "data_transferencia", nullable = false)
    private LocalDate dataTransferencia;
}
