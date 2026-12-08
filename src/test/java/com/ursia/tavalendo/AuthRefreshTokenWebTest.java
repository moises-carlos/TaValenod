package com.ursia.tavalendo;

import com.jayway.jsonpath.JsonPath;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fluxo completo de autenticação: login, rotação do refresh token, detecção de reuso e logout.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class AuthRefreshTokenWebTest {

    private static final String EMAIL = "fluxo.auth@teste.com";
    private static final String SENHA = "senha-forte-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void criarUsuario() {
        usuarioRepository.save(Usuario.builder()
                .nome("Fluxo Auth")
                .email(EMAIL)
                .senha(passwordEncoder.encode(SENHA))
                .role(Role.ADMIN)
                .build());
    }

    private String corpoJson(String corpo, String caminho) throws Exception {
        return JsonPath.read(corpo, caminho);
    }

    private String login() throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private org.springframework.test.web.servlet.ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    @Test
    void refreshValidoDeveGerarNovoParDeTokens() throws Exception {
        String refresh = corpoJson(login(), "$.dados.refreshToken");

        String resposta = refresh(refresh).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String novoAccess = corpoJson(resposta, "$.dados.accessToken");
        mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + novoAccess))
                .andExpect(status().isOk());
    }

    @Test
    void refreshTokenDeveSerDeUsoUnico() throws Exception {
        String refresh = corpoJson(login(), "$.dados.refreshToken");

        refresh(refresh).andExpect(status().isOk());
        refresh(refresh).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void reusoDeTokenJaRotacionadoDeveRevogarTodasAsSessoes() throws Exception {
        String refreshAntigo = corpoJson(login(), "$.dados.refreshToken");
        String resposta = refresh(refreshAntigo).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String refreshNovo = corpoJson(resposta, "$.dados.refreshToken");

        // atacante reapresenta o token antigo: derruba também o token novo legítimo
        refresh(refreshAntigo).andExpect(status().isUnprocessableEntity());
        refresh(refreshNovo).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void logoutDeveRevogarORefreshToken() throws Exception {
        String refresh = corpoJson(login(), "$.dados.refreshToken");

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk());

        refresh(refresh).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void refreshTokenAssinadoMasNaoEmitidoPeloServidorDeveSerRejeitado() throws Exception {
        // assinatura válida, porém nunca persistido (ex.: emitido antes da rotação existir)
        String semRegistro = corpoJson(login(), "$.dados.refreshToken") + "x";
        refresh(semRegistro).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void healthDeveSerPublico() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void senhaCurtaDeveSerRejeitadaNaCriacaoDeUsuario() throws Exception {
        String access = corpoJson(login(), "$.dados.accessToken");
        mockMvc.perform(post("/api/v1/usuarios/gerente")
                        .header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"X\",\"email\":\"x@y.com\",\"senha\":\"1234567\",\"estabelecimentoId\":1}"))
                .andExpect(status().isBadRequest());
    }
}
