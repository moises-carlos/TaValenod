package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Busca paginada: vários status/categorias, termo livre (nome, categoria, lote, código)
 * e isolamento por loja.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class BuscaProdutosWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;

    private String token;

    @BeforeEach
    void preparar() {
        Estabelecimento loja = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja Busca").cnpj("93000000000001").build());
        Estabelecimento outra = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Outra Loja").cnpj("93000000000002").build());

        salvar(loja, "Leite Integral", "Laticínios", "L-100", "7890000000001", SituacaoValidade.CRITICO);
        salvar(loja, "Iogurte Natural", "Laticínios", "L-200", "7890000000002", SituacaoValidade.VENCIDO);
        salvar(loja, "Pão de Forma", "Padaria", "P-1", "7890000000003", SituacaoValidade.OK);
        salvar(loja, "Biscoito 50% Cacau", "Mercearia", "M-1", "7890000000004", SituacaoValidade.ATENCAO);
        salvar(outra, "Leite da Outra Loja", "Laticínios", "X-1", "7890000000009", SituacaoValidade.CRITICO);

        Usuario operador = usuarioRepository.save(Usuario.builder().nome("Operador").email("operador.busca@teste.com")
                .senha("hash-irrelevante").role(Role.OPERADOR).estabelecimento(loja).build());
        token = "Bearer " + provedorTokenJwt.gerarAccessToken(operador.getEmail(), operador.getRole().name());
    }

    private void salvar(Estabelecimento loja, String nome, String categoria, String lote, String codigo,
                        SituacaoValidade situacao) {
        produtoRepository.save(Produto.builder().nome(nome).categoria(categoria).lote(lote).codigoBarras(codigo)
                .quantidade(5).dataValidade(LocalDate.now().plusDays(10)).situacaoValidade(situacao)
                .estabelecimento(loja).build());
    }

    @Test
    void listagemPadraoEhPaginadaEIsolaALoja() throws Exception {
        mockMvc.perform(get("/api/v1/produtos").header("Authorization", token).param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(3))
                .andExpect(jsonPath("$.dados.totalElements").value(4))
                .andExpect(jsonPath("$.dados.content[*].nome", not(hasItem("Leite da Outra Loja"))));
    }

    @Test
    void filtraPorVariasSituacoes() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/buscar").header("Authorization", token)
                        .param("situacao", "CRITICO").param("situacao", "VENCIDO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content[*].nome",
                        containsInAnyOrder("Leite Integral", "Iogurte Natural")));
    }

    @Test
    void filtraPorVariasCategoriasSemDiferenciarMaiusculas() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/buscar").header("Authorization", token)
                        .param("categoria", "padaria").param("categoria", "MERCEARIA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content[*].nome",
                        containsInAnyOrder("Pão de Forma", "Biscoito 50% Cacau")));
    }

    @Test
    void termoProcuraEmLoteECodigoDeBarras() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/buscar").header("Authorization", token).param("termo", "l-2"))
                .andExpect(jsonPath("$.dados.content[*].nome", containsInAnyOrder("Iogurte Natural")));
        mockMvc.perform(get("/api/v1/produtos/buscar").header("Authorization", token).param("termo", "0000003"))
                .andExpect(jsonPath("$.dados.content[*].nome", containsInAnyOrder("Pão de Forma")));
    }

    @Test
    void termoTrataPorcentagemComoTextoEFicaNaLoja() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/buscar").header("Authorization", token).param("termo", "50%"))
                .andExpect(jsonPath("$.dados.content[*].nome", containsInAnyOrder("Biscoito 50% Cacau")));
        mockMvc.perform(get("/api/v1/produtos/buscar").header("Authorization", token).param("termo", "leite"))
                .andExpect(jsonPath("$.dados.totalElements").value(1));
    }

    @Test
    void paginaEOrdena() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/buscar").header("Authorization", token)
                        .param("size", "2").param("page", "1").param("sort", "nome,asc"))
                .andExpect(jsonPath("$.dados.totalElements").value(4))
                .andExpect(jsonPath("$.dados.content[0].nome").value("Leite Integral"))
                .andExpect(jsonPath("$.dados.content[1].nome").value("Pão de Forma"));
    }
}
