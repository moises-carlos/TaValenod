package com.ursia.tavalendo.modules.produto.service;

import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Grava uma saída de estoque: a movimentação no histórico e o novo estoque do produto.
 * Fica separado dos services para ser usado tanto pela baixa explícita quanto pela edição
 * de produto (redução de quantidade vira {@link MotivoBaixa#AJUSTE}) sem dependência circular.
 */
@Component
@RequiredArgsConstructor
public class RegistradorBaixa {

    private final ProdutoRepository produtoRepository;
    private final MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    /**
     * Registra a movimentação e atualiza o estoque do produto; desativa o produto quando zera.
     * Quem chama é responsável por já ter validado que o usuário pode agir sobre este produto
     * (loja do usuário, ou loja da rede do GERENTE_REDE).
     */
    public void registrar(Produto produto, MotivoBaixa motivo, int quantidade) {
        int estoque = produto.getQuantidade();
        if (quantidade > estoque) {
            throw new RegraNegocioException(
                    "A quantidade da baixa (" + quantidade + ") é maior que o estoque disponível (" + estoque + ").");
        }
        meterRegistry.counter("tavalendo.baixas", "motivo", motivo.name()).increment(quantidade);
        LocalDate hoje = LocalDate.now(clock);
        movimentacaoBaixaRepository.save(MovimentacaoBaixa.builder()
                .estabelecimentoId(produto.getEstabelecimento().getId())
                .produtoId(produto.getId())
                .produtoNome(produto.getNome())
                .categoria(produto.getCategoria())
                .quantidade(quantidade)
                .motivo(motivo)
                .dataBaixa(hoje)
                .precoCustoUnitario(produto.getPrecoCusto())
                .precoVendaUnitario(produto.getPrecoVenda())
                .build());

        produto.setQuantidade(estoque - quantidade);
        if (produto.getQuantidade() == 0) {
            produto.setMotivoBaixa(motivo);
            produto.setDataBaixa(hoje);
            produto.setAtivo(false);
        }
        produtoRepository.save(produto);
    }
}
