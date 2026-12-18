package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.admin.model.AcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.repository.AcaoAdminRepository;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.rede.model.Rede;
import com.ursia.tavalendo.modules.rede.repository.RedeRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Gestão pelo ADMIN (fase 3): lojas, produtos e usuários, sempre com registro no log de ações.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class AdminGestaoWebTest {

    private static final String SENHA = "senha-forte-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private RedeRepository redeRepository;
    @Autowired private AcaoAdminRepository acaoAdminRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private PasswordEncoder passwordEncoder;

    private Estabelecimento loja;
    private Estabelecimento outraLoja;
    private Usuario admin;
    private Usuario gerente;
    private Usuario operador;
    private Produto produto;

    @BeforeEach
    void preparar() {
        loja = estabelecimentoRepository.save(Estabelecimento.builder().nome("Loja Gestão").cnpj("94000000000001").build());
        outraLoja = estabelecimentoRepository.save(Estabelecimento.builder().nome("Outra Gestão").cnpj("94000000000002").build());
        admin = usuario("Admin Gestão", "admin.gestao@teste.com", Role.ADMIN, null);
        gerente = usuario("Gerente Gestão", "gerente.gestao@teste.com", Role.GERENTE, loja);
        operador = usuario("Operador Gestão", "operador.gestao@teste.com", Role.OPERADOR, loja);
        produto = produtoRepository.save(Produto.builder().nome("Iogurte").categoria("Laticínios").quantidade(6)
                .dataValidade(LocalDate.now().plusDays(20)).situacaoValidade(SituacaoValidade.OK).estabelecimento(loja)
                .precoCusto(new BigDecimal("2.50")).build());
    }

    private Usuario usuario(String nome, String email, Role role, Estabelecimento est) {
        return usuarioRepository.save(Usuario.builder().nome(nome).email(email)
                .senha(passwordEncoder.encode(SENHA)).role(role).estabelecimento(est).build());
    }

    private String bearer(Usuario u) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(u.getEmail(), u.getRole().name());
    }

    private List<AcaoAdmin> acoes(TipoAcaoAdmin tipo) {
        return acaoAdminRepository.findAll().stream().filter(a -> a.getAcao() == tipo).toList();
    }

    @Test
    void adminEditaDesativaEReativaLojaComLog() throws Exception {
        String url = "/api/v1/admin/estabelecimentos/" + loja.getId();
        mockMvc.perform(put(url).header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Loja Gestão Centro\",\"cnpj\":\"94000000000001\",\"telefone\":\"1199999\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.nome").value("Loja Gestão Centro"))
                .andExpect(jsonPath("$.dados.telefone").value("1199999"));
        assertThat(acoes(TipoAcaoAdmin.ESTABELECIMENTO_ATUALIZADO)).singleElement()
                .satisfies(a -> assertThat(a.getDetalhes()).contains("nome: Loja Gestão -> Loja Gestão Centro"));

        // CNPJ de outra loja é recusado.
        mockMvc.perform(put(url).header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"X\",\"cnpj\":\"94000000000002\"}"))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(put(url + "/desativar").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.ativo").value(false));
        // Usuário de loja desativada perde o acesso na hora.
        mockMvc.perform(get("/api/v1/produtos").header("Authorization", bearer(gerente)))
                .andExpect(status().is(402));
        // A listagem com inativas mostra a loja; a padrão não.
        mockMvc.perform(get("/api/v1/admin/estabelecimentos").param("incluirInativas", "true")
                        .header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.dados[?(@.id == " + loja.getId() + ")].ativo").value(false));

        mockMvc.perform(put(url + "/reativar").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.ativo").value(true));
        assertThat(acoes(TipoAcaoAdmin.ESTABELECIMENTO_EXCLUIDO)).hasSize(1);
        assertThat(acoes(TipoAcaoAdmin.ESTABELECIMENTO_REATIVADO)).hasSize(1);
        mockMvc.perform(get("/api/v1/produtos").header("Authorization", bearer(gerente)))
                .andExpect(status().isOk());
    }

    @Test
    void adminEditaDaBaixaEExcluiProdutoComLog() throws Exception {
        String url = "/api/v1/admin/estabelecimentos/" + loja.getId() + "/produtos/" + produto.getId();
        mockMvc.perform(put(url).header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Iogurte natural\",\"categoria\":\"Laticínios\",\"quantidade\":5,"
                                + "\"dataValidade\":\"" + LocalDate.now().plusDays(20) + "\",\"precoCusto\":2.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.nome").value("Iogurte natural"))
                .andExpect(jsonPath("$.dados.quantidade").value(5));
        assertThat(acoes(TipoAcaoAdmin.PRODUTO_EDITADO)).singleElement().satisfies(a -> {
            assertThat(a.getEstabelecimentoId()).isEqualTo(loja.getId());
            assertThat(a.getDetalhes()).contains("quantidade: 6 -> 5").doesNotContain("custo");
        });

        mockMvc.perform(post(url + "/baixa").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"DESCARTADO\",\"quantidade\":2}"))
                .andExpect(status().isOk());
        assertThat(acoes(TipoAcaoAdmin.PRODUTO_BAIXA)).singleElement()
                .satisfies(a -> assertThat(a.getDetalhes()).contains("2 un").contains("DESCARTADO"));

        // Produto não pertence à outra loja.
        mockMvc.perform(delete("/api/v1/admin/estabelecimentos/" + outraLoja.getId() + "/produtos/" + produto.getId())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete(url).header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
        assertThat(acoes(TipoAcaoAdmin.PRODUTO_EXCLUIDO)).hasSize(1);
        mockMvc.perform(get(url).header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void naoAdminNaoUsaRotasDeGestao() throws Exception {
        mockMvc.perform(put("/api/v1/admin/estabelecimentos/" + loja.getId() + "/desativar")
                        .header("Authorization", bearer(gerente)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/usuarios").header("Authorization", bearer(gerente)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminBuscaCriaEditaEDesativaUsuarios() throws Exception {
        mockMvc.perform(get("/api/v1/admin/usuarios").param("estabelecimentoId", loja.getId().toString())
                        .param("termo", "operador").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].estabelecimentoNome").value("Loja Gestão"));

        mockMvc.perform(post("/api/v1/admin/usuarios").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Novo Op\",\"email\":\"Novo.Op@Teste.com\",\"senha\":\"12345678\","
                                + "\"role\":\"OPERADOR\",\"estabelecimentoId\":" + outraLoja.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.email").value("novo.op@teste.com"))
                .andExpect(jsonPath("$.dados.estabelecimentoNome").value("Outra Gestão"));

        // Sem loja para perfil de loja, ou criando ADMIN: recusado.
        mockMvc.perform(post("/api/v1/admin/usuarios").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"X\",\"email\":\"x@teste.com\",\"senha\":\"12345678\",\"role\":\"GERENTE\"}"))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(post("/api/v1/admin/usuarios").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"X\",\"email\":\"x@teste.com\",\"senha\":\"12345678\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnprocessableEntity());

        String url = "/api/v1/admin/usuarios/" + operador.getId();
        mockMvc.perform(put(url).header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Operador Promovido\",\"role\":\"GERENTE\",\"estabelecimentoId\":"
                                + loja.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.role").value("GERENTE"));
        assertThat(acoes(TipoAcaoAdmin.USUARIO_ATUALIZADO)).singleElement()
                .satisfies(a -> assertThat(a.getDetalhes()).contains("perfil: OPERADOR -> GERENTE"));

        mockMvc.perform(put(url + "/senha").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senha\":\"nova-senha-123\"}"))
                .andExpect(status().isOk());
        assertThat(passwordEncoder.matches("nova-senha-123", usuarioRepository.findById(operador.getId()).orElseThrow().getSenha()))
                .isTrue();

        mockMvc.perform(put(url + "/desativar").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.ativo").value(false));
        mockMvc.perform(get("/api/v1/admin/usuarios").param("situacao", "INATIVOS").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.dados.content[0].id").value(operador.getId()));
        mockMvc.perform(put(url + "/reativar").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.ativo").value(true));

        assertThat(acoes(TipoAcaoAdmin.USUARIO_CRIADO)).hasSize(1);
        assertThat(acoes(TipoAcaoAdmin.USUARIO_SENHA_REDEFINIDA)).hasSize(1);
        assertThat(acoes(TipoAcaoAdmin.USUARIO_EXCLUIDO)).hasSize(1);
        assertThat(acoes(TipoAcaoAdmin.USUARIO_REATIVADO)).hasSize(1);
    }

    @Test
    void adminNaoAlteraOutroAdminNemASiMesmo() throws Exception {
        Usuario outroAdmin = usuario("Outro", "outro.admin@teste.com", Role.ADMIN, null);
        mockMvc.perform(put("/api/v1/admin/usuarios/" + outroAdmin.getId() + "/desativar")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(put("/api/v1/admin/usuarios/" + admin.getId() + "/senha").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"nova-senha-123\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void adminCriaGerenteDeRedeERenomeiaRede() throws Exception {
        Rede rede = redeRepository.save(Rede.builder().nome("Rede Gestão").build());
        mockMvc.perform(post("/api/v1/admin/usuarios").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"GR\",\"email\":\"gr.gestao@teste.com\",\"senha\":\"12345678\","
                                + "\"role\":\"GERENTE_REDE\",\"redeId\":" + rede.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.redeNome").value("Rede Gestão"))
                .andExpect(jsonPath("$.dados.estabelecimentoId").doesNotExist());

        mockMvc.perform(put("/api/v1/redes/" + rede.getId()).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Rede Sul\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.nome").value("Rede Sul"));
        assertThat(acoes(TipoAcaoAdmin.REDE_ATUALIZADA)).hasSize(1);
    }
}
