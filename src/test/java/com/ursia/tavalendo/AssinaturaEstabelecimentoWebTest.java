package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suspensão e reativação da assinatura de uma loja pelo ADMIN: a loja suspensa perde o acesso
 * no login, no uso de tokens já emitidos, e só o ADMIN pode alterar a situação.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class AssinaturaEstabelecimentoWebTest {

    private static final String SENHA = "senha-forte-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private PasswordEncoder passwordEncoder;

    private Estabelecimento loja;
    private Usuario admin;
    private Usuario gerente;

    @BeforeEach
    void preparar() {
        loja = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Mercado Assinante").cnpj("91000000000001").build());
        admin = usuarioRepository.save(Usuario.builder().nome("Admin").email("admin.assinatura@teste.com")
                .senha(passwordEncoder.encode(SENHA)).role(Role.ADMIN).build());
        gerente = usuarioRepository.save(Usuario.builder().nome("Gerente").email("gerente.assinatura@teste.com")
                .senha(passwordEncoder.encode(SENHA)).role(Role.GERENTE).estabelecimento(loja).build());
    }

    private String bearer(Usuario usuario) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(usuario.getEmail(), usuario.getRole().name());
    }

    private void alterarAssinatura(String situacao) throws Exception {
        mockMvc.perform(put("/api/v1/estabelecimentos/{id}/assinatura", loja.getId())
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"" + situacao + "\",\"venceEm\":\"2027-01-10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.situacaoAssinatura").value(situacao))
                .andExpect(jsonPath("$.dados.assinaturaVenceEm").value("2027-01-10"));
    }

    private org.springframework.test.web.servlet.ResultActions login(String senha) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + gerente.getEmail() + "\",\"senha\":\"" + senha + "\"}"));
    }

    @Test
    void lojaNovaComecaComAssinaturaAtiva() {
        assertThat(loja.getSituacaoAssinatura()).isEqualTo(SituacaoAssinatura.ATIVA);
    }

    @Test
    void lojaSuspensaPerdeAcessoMesmoComTokenJaEmitido() throws Exception {
        String tokenAntigo = bearer(gerente);
        alterarAssinatura("SUSPENSA");

        mockMvc.perform(get("/api/v1/produtos").header("Authorization", tokenAntigo))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402));
    }

    @Test
    void lojaSuspensaNaoConsegueFazerLogin() throws Exception {
        alterarAssinatura("SUSPENSA");

        login(SENHA).andExpect(status().isPaymentRequired());
    }

    @Test
    void senhaErradaNaoRevelaQueALojaEstaSuspensa() throws Exception {
        alterarAssinatura("SUSPENSA");

        login("senha-errada-999").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void reativarDevolveOAcesso() throws Exception {
        alterarAssinatura("SUSPENSA");
        alterarAssinatura("ATIVA");

        mockMvc.perform(get("/api/v1/produtos").header("Authorization", bearer(gerente)))
                .andExpect(status().isOk());
        login(SENHA).andExpect(status().isOk());
    }

    @Test
    void somenteAdminAlteraAssinatura() throws Exception {
        mockMvc.perform(put("/api/v1/estabelecimentos/{id}/assinatura", loja.getId())
                        .header("Authorization", bearer(gerente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"ATIVA\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminListaUsuariosDaLoja() throws Exception {
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}/usuarios", loja.getId())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.length()").value(1))
                .andExpect(jsonPath("$.dados[0].email").value(gerente.getEmail()));

        mockMvc.perform(get("/api/v1/estabelecimentos/{id}/usuarios", loja.getId())
                        .header("Authorization", bearer(gerente)))
                .andExpect(status().isForbidden());
    }
}
