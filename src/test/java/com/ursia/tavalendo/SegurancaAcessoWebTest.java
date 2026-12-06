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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da camada web que garantem isolamento entre estabelecimentos,
 * restrição por papel nos endpoints herdados do CRUD genérico e
 * separação entre access token e refresh token.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class SegurancaAcessoWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;

    private Estabelecimento lojaA;
    private Estabelecimento lojaB;
    private Produto produtoDaLojaA;
    private Usuario operadorA;
    private Usuario operadorB;

    @BeforeEach
    void preparar() {
        lojaA = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja A").cnpj("90000000000001").build());
        lojaB = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja B").cnpj("90000000000002").build());

        produtoDaLojaA = produtoRepository.save(Produto.builder()
                .nome("Leite da Loja A")
                .quantidade(10)
                .dataValidade(LocalDate.now().plusDays(10))
                .situacaoValidade(SituacaoValidade.ATENCAO)
                .estabelecimento(lojaA)
                .build());

        operadorA = criarUsuario("operador.a@teste.com", Role.OPERADOR, lojaA);
        operadorB = criarUsuario("operador.b@teste.com", Role.OPERADOR, lojaB);
    }

    private Usuario criarUsuario(String email, Role role, Estabelecimento loja) {
        return usuarioRepository.save(Usuario.builder()
                .nome(email)
                .email(email)
                .senha("hash-irrelevante")
                .role(role)
                .estabelecimento(loja)
                .build());
    }

    private String bearer(Usuario usuario) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(usuario.getEmail(), usuario.getRole().name());
    }

    @Test
    void naoDevePermitirLerProdutoDeOutraLojaPorId() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/{id}", produtoDaLojaA.getId())
                        .header("Authorization", bearer(operadorB)))
                .andExpect(status().isNotFound());
    }

    @Test
    void devePermitirLerProdutoDaPropriaLojaPorId() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/{id}", produtoDaLojaA.getId())
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk());
    }

    @Test
    void naoDevePermitirExcluirProdutoDeOutraLoja() throws Exception {
        mockMvc.perform(delete("/api/v1/produtos/{id}", produtoDaLojaA.getId())
                        .header("Authorization", bearer(operadorB)))
                .andExpect(status().isNotFound());

        assertThat(produtoRepository.findById(produtoDaLojaA.getId()).orElseThrow().getAtivo()).isTrue();
    }

    @Test
    void naoDevePermitirQueNaoAdminExcluaEstabelecimento() throws Exception {
        mockMvc.perform(delete("/api/v1/estabelecimentos/{id}", lojaA.getId())
                        .header("Authorization", bearer(operadorB)))
                .andExpect(status().isForbidden());

        assertThat(estabelecimentoRepository.findById(lojaA.getId()).orElseThrow().getAtivo()).isTrue();
    }

    @Test
    void naoDevePermitirQueNaoAdminListeEstabelecimentos() throws Exception {
        mockMvc.perform(get("/api/v1/estabelecimentos")
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void naoDevePermitirVerEstabelecimentoDeOutraLoja() throws Exception {
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}", lojaA.getId())
                        .header("Authorization", bearer(operadorB)))
                .andExpect(status().isNotFound());
    }

    @Test
    void devePermitirVerOProprioEstabelecimento() throws Exception {
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}", lojaA.getId())
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk());
    }

    @Test
    void naoDevePermitirLerDadosDeOutroUsuario() throws Exception {
        mockMvc.perform(get("/api/v1/usuarios/{id}", operadorA.getId())
                        .header("Authorization", bearer(operadorB)))
                .andExpect(status().isForbidden());
    }

    @Test
    void devePermitirLerOProprioUsuario() throws Exception {
        mockMvc.perform(get("/api/v1/usuarios/{id}", operadorA.getId())
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk());
    }

    @Test
    void refreshTokenNaoDeveServirComoAccessToken() throws Exception {
        String refresh = provedorTokenJwt.gerarRefreshToken(operadorA.getEmail(), "OPERADOR");

        mockMvc.perform(get("/api/v1/produtos")
                        .header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessTokenNaoDeveServirNoEndpointDeRefresh() throws Exception {
        String access = provedorTokenJwt.gerarAccessToken(operadorA.getEmail(), "OPERADOR");

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + access + "\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void refreshTokenValidoDeveGerarNovosTokens() throws Exception {
        String refresh = provedorTokenJwt.gerarRefreshToken(operadorA.getEmail(), "OPERADOR");

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk());
    }
}
