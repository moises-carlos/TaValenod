package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import com.ursia.tavalendo.security.jwt.ProvedorTokenJwt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Editar a quantidade de um produto: aumentar é reposição (sem movimentação);
 * reduzir gera uma baixa AJUSTE no histórico, que não entra como perda.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class EdicaoQuantidadeWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;

    private Estabelecimento loja;
    private String token;
    private Produto produto;

    @BeforeEach
    void preparar() {
        loja = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja Ajuste").cnpj("94000000000001").build());
        Usuario operador = usuarioRepository.save(Usuario.builder().nome("Operador").email("op.ajuste@teste.com")
                .senha("hash").role(Role.OPERADOR).estabelecimento(loja).build());
        token = "Bearer " + provedorTokenJwt.gerarAccessToken(operador.getEmail(), operador.getRole().name());
        produto = produtoRepository.save(Produto.builder()
                .nome("Queijo").categoria("Laticínios").quantidade(10)
                .precoCusto(new BigDecimal("8.00"))
                .dataValidade(LocalDate.now().plusDays(60))
                .situacaoValidade(SituacaoValidade.OK)
                .estabelecimento(loja).build());
    }

    private void editarQuantidade(int quantidade) throws Exception {
        String corpo = """
                {"nome":"Queijo","categoria":"Laticínios","quantidade":%d,
                 "dataValidade":"%s","precoCusto":8.00}
                """.formatted(quantidade, LocalDate.now().plusDays(60));
        mockMvc.perform(put("/api/v1/produtos/{id}", produto.getId())
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.quantidade").value(quantidade));
    }

    private List<MovimentacaoBaixa> movimentacoes() {
        return movimentacaoBaixaRepository.findAll().stream()
                .filter(m -> m.getProdutoId().equals(produto.getId()))
                .toList();
    }

    @Test
    void aumentarQuantidadeNaoGeraMovimentacao() throws Exception {
        editarQuantidade(15);

        assertThat(produtoRepository.findById(produto.getId()).orElseThrow().getQuantidade()).isEqualTo(15);
        assertThat(movimentacoes()).isEmpty();
    }

    @Test
    void reduzirQuantidadeGeraBaixaDeAjusteQueNaoContaComoPerda() throws Exception {
        editarQuantidade(7);

        Produto atualizado = produtoRepository.findById(produto.getId()).orElseThrow();
        assertThat(atualizado.getQuantidade()).isEqualTo(7);
        assertThat(atualizado.getAtivo()).isTrue();

        List<MovimentacaoBaixa> movs = movimentacoes();
        assertThat(movs).hasSize(1);
        assertThat(movs.get(0).getMotivo()).isEqualTo(MotivoBaixa.AJUSTE);
        assertThat(movs.get(0).getQuantidade()).isEqualTo(3);

        mockMvc.perform(get("/api/v1/produtos/historico").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content[0].motivo").value("AJUSTE"));
        mockMvc.perform(get("/api/v1/produtos/relatorios/perdas").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.valorTotalPerdido").value(0));
    }

    @Test
    void manterQuantidadeNaoGeraMovimentacao() throws Exception {
        editarQuantidade(10);
        assertThat(movimentacoes()).isEmpty();
    }
}
