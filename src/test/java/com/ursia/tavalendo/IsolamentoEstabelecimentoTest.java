package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.produto.specification.ProdutoSpecification;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@AutoConfigureTestDatabase
class IsolamentoEstabelecimentoTest {

    @Autowired
    private EstabelecimentoRepository estabelecimentoRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository movimentacaoBaixaRepository;

    @Test
    void naoDeveRetornarProdutosDeOutroEstabelecimento() {
        Estabelecimento lojaA = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja A").cnpj("11111111111111").build());
        Estabelecimento lojaB = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja B").cnpj("22222222222222").build());

        produtoRepository.save(com.ursia.tavalendo.modules.produto.model.Produto.builder()
                .nome("Produto da Loja A")
                .quantidade(10)
                .dataValidade(LocalDate.now().plusDays(10))
                .situacaoValidade(com.ursia.tavalendo.modules.produto.model.SituacaoValidade.ATENCAO)
                .estabelecimento(lojaA)
                .build());

        produtoRepository.save(com.ursia.tavalendo.modules.produto.model.Produto.builder()
                .nome("Produto da Loja B")
                .quantidade(5)
                .dataValidade(LocalDate.now().plusDays(10))
                .situacaoValidade(com.ursia.tavalendo.modules.produto.model.SituacaoValidade.ATENCAO)
                .estabelecimento(lojaB)
                .build());

        var resultado = produtoRepository.findAll(
                ProdutoSpecification.filtrar(lojaA.getId(), null, null, null, null, null),
                PageRequest.of(0, 10)
        );

        assertThat(resultado.getContent()).hasSize(1);
        assertThat(resultado.getContent().get(0).getNome()).isEqualTo("Produto da Loja A");
    }

    @Test
    void deveRetornarHistoricoDeBaixasIsoladoPorEstabelecimento() {
        Estabelecimento lojaA = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja Histórico A").cnpj("33333333333333").build());
        Estabelecimento lojaB = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja Histórico B").cnpj("44444444444444").build());

        movimentacaoBaixaRepository.save(com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa.builder()
                .estabelecimentoId(lojaA.getId())
                .produtoId(1L)
                .produtoNome("Produto Baixado Loja A")
                .quantidade(2)
                .motivo(com.ursia.tavalendo.modules.produto.model.MotivoBaixa.DESCARTADO)
                .dataBaixa(LocalDate.now())
                .build());
        movimentacaoBaixaRepository.save(com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa.builder()
                .estabelecimentoId(lojaB.getId())
                .produtoId(2L)
                .produtoNome("Produto Baixado Loja B")
                .quantidade(1)
                .motivo(com.ursia.tavalendo.modules.produto.model.MotivoBaixa.VENDIDO)
                .dataBaixa(LocalDate.now())
                .build());

        var resultado = movimentacaoBaixaRepository.findAll(
                com.ursia.tavalendo.modules.produto.specification.MovimentacaoBaixaSpecification
                        .filtrar(lojaA.getId(), null, null, null),
                PageRequest.of(0, 10)
        );

        assertThat(resultado.getContent()).hasSize(1);
        assertThat(resultado.getContent().get(0).getProdutoNome()).isEqualTo("Produto Baixado Loja A");
        assertThat(resultado.getContent().get(0).getMotivo())
                .isEqualTo(com.ursia.tavalendo.modules.produto.model.MotivoBaixa.DESCARTADO);
    }

    @Test
    void deveIsolarBuscaDeCodigoDeBarrasPorEstabelecimento() {
        Estabelecimento lojaA = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja EAN A").cnpj("55555555555555").build());
        Estabelecimento lojaB = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja EAN B").cnpj("66666666666666").build());

        produtoRepository.save(com.ursia.tavalendo.modules.produto.model.Produto.builder()
                .nome("Café Torrado Loja A")
                .categoria("Matinais")
                .codigoBarras("7899999000001")
                .quantidade(10)
                .dataValidade(LocalDate.now().plusDays(30))
                .situacaoValidade(com.ursia.tavalendo.modules.produto.model.SituacaoValidade.ATENCAO)
                .estabelecimento(lojaA)
                .build());

        var buscaLojaA = produtoRepository
                .findFirstByEstabelecimentoIdAndCodigoBarrasOrderByAtivoDescCriadoEmDesc(
                        lojaA.getId(), "7899999000001");
        var buscaLojaB = produtoRepository
                .findFirstByEstabelecimentoIdAndCodigoBarrasOrderByAtivoDescCriadoEmDesc(
                        lojaB.getId(), "7899999000001");

        assertThat(buscaLojaA).isPresent();
        assertThat(buscaLojaA.get().getNome()).isEqualTo("Café Torrado Loja A");

        assertThat(buscaLojaB).isEmpty();
    }
}