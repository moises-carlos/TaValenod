package com.ursia.tavalendo;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Requisições malformadas devem responder 4xx no envelope padrão, e não 500
 * (antes caíam no handler genérico de exceções).
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class ErrosRequisicaoWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;

    private String token;

    @BeforeEach
    void preparar() {
        Estabelecimento loja = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja Erros").cnpj("92000000000001").build());
        Usuario operador = usuarioRepository.save(Usuario.builder().nome("Operador").email("operador.erros@teste.com")
                .senha("hash-irrelevante").role(Role.OPERADOR).estabelecimento(loja).build());
        token = "Bearer " + provedorTokenJwt.gerarAccessToken(operador.getEmail(), operador.getRole().name());
    }

    @Test
    void enumInvalidoNaBuscaResponde400() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/buscar").param("situacao", "XYZ").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").value("Valor inválido para o parâmetro 'situacao'."));
    }

    @Test
    void idNaoNumericoResponde400() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/{id}", "abc").header("Authorization", token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ordenacaoPorCampoInexistenteResponde400() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/buscar").param("sort", "campoQueNaoExiste").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Campo de ordenação inválido: campoQueNaoExiste."));
    }

    @Test
    void importacaoSemArquivoResponde400() throws Exception {
        mockMvc.perform(multipart("/api/v1/produtos/importar").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Parte obrigatória ausente: arquivo."));
    }

    @Test
    void metodoNaoSuportadoResponde405() throws Exception {
        mockMvc.perform(patch("/api/v1/produtos/alertas").header("Authorization", token))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void tipoDeConteudoNaoSuportadoResponde415() throws Exception {
        mockMvc.perform(post("/api/v1/produtos").header("Authorization", token)
                        .contentType(MediaType.TEXT_PLAIN).content("nome=Leite"))
                .andExpect(status().isUnsupportedMediaType());
    }
}
