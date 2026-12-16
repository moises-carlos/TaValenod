package com.ursia.tavalendo;

import com.jayway.jsonpath.JsonPath;
import com.ursia.tavalendo.modules.admin.model.AcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.repository.AcaoAdminRepository;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Log de ações do ADMIN: as ações administrativas ficam registradas com o autor, e só o ADMIN
 * consulta o histórico em {@code /api/v1/admin/acoes}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class AcaoAdminWebTest {

    private static final String SENHA = "senha-forte-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private AcaoAdminRepository acaoAdminRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private PasswordEncoder passwordEncoder;

    private Estabelecimento loja;
    private Usuario admin;
    private Usuario gerente;

    @BeforeEach
    void preparar() {
        loja = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Mercado Auditado").cnpj("92000000000001").build());
        admin = usuarioRepository.save(Usuario.builder().nome("Admin").email("admin.acoes@teste.com")
                .senha(passwordEncoder.encode(SENHA)).role(Role.ADMIN).build());
        gerente = usuarioRepository.save(Usuario.builder().nome("Gerente").email("gerente.acoes@teste.com")
                .senha(passwordEncoder.encode(SENHA)).role(Role.GERENTE).estabelecimento(loja).build());
    }

    private String bearer(Usuario usuario) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(usuario.getEmail(), usuario.getRole().name());
    }

    private List<AcaoAdmin> acoes(TipoAcaoAdmin tipo) {
        return acaoAdminRepository.findAll().stream().filter(a -> a.getAcao() == tipo).toList();
    }

    @Test
    void suspenderAssinaturaFicaRegistradoComOAutor() throws Exception {
        mockMvc.perform(put("/api/v1/estabelecimentos/{id}/assinatura", loja.getId())
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"SUSPENSA\",\"venceEm\":\"2027-01-10\"}"))
                .andExpect(status().isOk());

        List<AcaoAdmin> registradas = acoes(TipoAcaoAdmin.ASSINATURA_ATUALIZADA);
        assertThat(registradas).hasSize(1);
        AcaoAdmin acao = registradas.get(0);
        assertThat(acao.getUsuarioId()).isEqualTo(admin.getId());
        assertThat(acao.getUsuarioEmail()).isEqualTo(admin.getEmail());
        assertThat(acao.getEstabelecimentoId()).isEqualTo(loja.getId());
        assertThat(acao.getDetalhes()).contains("ATIVA -> SUSPENSA").contains("2027-01-10");
    }

    @Test
    void cadastroDeLojaEGerenteEExclusaoFicamRegistrados() throws Exception {
        String resposta = mockMvc.perform(post("/api/v1/estabelecimentos")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Loja Nova\",\"cnpj\":\"92000000000002\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long novaLojaId = ((Number) JsonPath.read(resposta, "$.dados.id")).longValue();

        mockMvc.perform(post("/api/v1/usuarios/gerente")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Gerente Novo\",\"email\":\"novo.gerente@teste.com\","
                                + "\"senha\":\"" + SENHA + "\",\"estabelecimentoId\":" + novaLojaId + "}"))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/estabelecimentos/{id}", novaLojaId)
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk());

        assertThat(acoes(TipoAcaoAdmin.ESTABELECIMENTO_CRIADO)).singleElement()
                .satisfies(a -> assertThat(a.getEstabelecimentoId()).isEqualTo(novaLojaId));
        assertThat(acoes(TipoAcaoAdmin.GERENTE_CRIADO)).singleElement()
                .satisfies(a -> assertThat(a.getDetalhes()).isEqualTo("novo.gerente@teste.com"));
        assertThat(acoes(TipoAcaoAdmin.ESTABELECIMENTO_EXCLUIDO)).singleElement()
                .satisfies(a -> assertThat(a.getDetalhes()).isEqualTo("Loja Nova"));
    }

    @Test
    void adminConsultaOHistoricoFiltrandoPorLoja() throws Exception {
        mockMvc.perform(put("/api/v1/estabelecimentos/{id}/assinatura", loja.getId())
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"ATIVA\",\"venceEm\":\"2027-02-10\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/acoes")
                        .param("estabelecimentoId", String.valueOf(loja.getId()))
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].acao").value("ASSINATURA_ATUALIZADA"))
                .andExpect(jsonPath("$.dados.content[0].usuarioEmail").value(admin.getEmail()));

        mockMvc.perform(get("/api/v1/admin/acoes")
                        .param("estabelecimentoId", "999999")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(0));
    }

    @Test
    void somenteAdminAcessaRotasDeAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/admin/acoes").header("Authorization", bearer(gerente)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/acoes"))
                .andExpect(status().isUnauthorized());
    }
}
