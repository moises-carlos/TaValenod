package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import com.ursia.tavalendo.security.jwt.ProvedorTokenJwt;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Correlação de requisições, acesso ao Actuator e métricas de negócio. */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class OperacaoWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private MeterRegistry meterRegistry;

    private String bearer(String email, Role role) {
        usuarioRepository.save(Usuario.builder().nome(email).email(email).senha("x").role(role).build());
        return "Bearer " + provedorTokenJwt.gerarAccessToken(email, role.name());
    }

    @Test
    void deveGerarRequestIdEAproveitarSoOsComFormatoSeguro() throws Exception {
        String gerado = mockMvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertThat(gerado).hasSize(36);

        mockMvc.perform(get("/actuator/health").header("X-Request-Id", "abc-12345678"))
                .andExpect(header().string("X-Request-Id", "abc-12345678"));

        // formato inseguro (quebra de linha / caracteres especiais) é descartado
        String descartado = mockMvc.perform(get("/actuator/health").header("X-Request-Id", "ruim id;<script>"))
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertThat(descartado).hasSize(36).doesNotContain("script");
    }

    @Test
    void healthEPublicoMasMetricasSoParaAdmin() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/metrics").header("Authorization", bearer("op@teste.com", Role.OPERADOR)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/prometheus").header("Authorization", bearer("adm@teste.com", Role.ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void loginDeveContarSucessosEFalhas() throws Exception {
        double antes = meterRegistry.counter("tavalendo.login", "resultado", "falha").count();
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ninguem@teste.com\",\"senha\":\"senha-errada-1\"}"))
                .andExpect(status().isUnprocessableEntity());
        assertThat(meterRegistry.counter("tavalendo.login", "resultado", "falha").count()).isEqualTo(antes + 1);
    }
}
