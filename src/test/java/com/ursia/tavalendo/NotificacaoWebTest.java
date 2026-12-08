package com.ursia.tavalendo;

import com.jayway.jsonpath.JsonPath;
import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;
import com.ursia.tavalendo.modules.notificacao.repository.CodigoVinculoTelegramRepository;
import com.ursia.tavalendo.modules.notificacao.repository.DispositivoPushRepository;
import com.ursia.tavalendo.modules.notificacao.repository.PreferenciaNotificacaoRepository;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.ResultadoPush;
import com.ursia.tavalendo.modules.notificacao.service.TelegramBotService;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Dispositivos, preferências, vínculo com Telegram (via bot) e mensagem de teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class NotificacaoWebTest {

    private static final String TOKEN_EXPO = "ExponentPushToken[abc123]";

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private DispositivoPushRepository dispositivoRepository;
    @Autowired private PreferenciaNotificacaoRepository preferenciaRepository;
    @Autowired private CodigoVinculoTelegramRepository codigoRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private TelegramBotService botService;
    @Autowired private Clock clock;

    @MockitoBean private ExpoPushClient expoPushClient;
    @MockitoBean private TelegramClient telegramClient;

    private Usuario ana;
    private Usuario bruno;

    @BeforeEach
    void preparar() {
        Estabelecimento loja = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja N").cnpj("70000000000001").build());
        ana = usuarioRepository.save(Usuario.builder().nome("Ana").email("ana@teste.com")
                .senha("x").role(Role.GERENTE).estabelecimento(loja).build());
        bruno = usuarioRepository.save(Usuario.builder().nome("Bruno").email("bruno@teste.com")
                .senha("x").role(Role.OPERADOR).estabelecimento(loja).build());
    }

    private String bearer(Usuario u) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(u.getEmail(), u.getRole().name());
    }

    private void registrarDispositivo(Usuario u, String token) throws Exception {
        mockMvc.perform(post("/api/v1/dispositivos").header("Authorization", bearer(u))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenExpo\":\"" + token + "\",\"plataforma\":\"android\"}"))
                .andExpect(status().isOk());
    }

    private String gerarCodigo(Usuario u) throws Exception {
        String resposta = mockMvc.perform(post("/api/v1/notificacoes/telegram/vinculo")
                        .header("Authorization", bearer(u)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.instrucao").exists())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.dados.codigo");
    }

    @Test
    void rotasDevemExigirAutenticacao() throws Exception {
        mockMvc.perform(get("/api/v1/notificacoes/preferencias")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/dispositivos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRegistrarDispositivoECriarPreferenciaPadrao() throws Exception {
        registrarDispositivo(ana, TOKEN_EXPO);

        mockMvc.perform(get("/api/v1/notificacoes/preferencias").header("Authorization", bearer(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.canalPush").value(true))
                .andExpect(jsonPath("$.dados.canalTelegram").value(false))
                .andExpect(jsonPath("$.dados.incluirAtencao").value(false))
                .andExpect(jsonPath("$.dados.horarioEnvio").value("08:00:00"))
                .andExpect(jsonPath("$.dados.telegramVinculado").value(false))
                .andExpect(jsonPath("$.dados.dispositivosRegistrados").value(1));
    }

    @Test
    void deveRejeitarTokenExpoInvalido() throws Exception {
        mockMvc.perform(post("/api/v1/dispositivos").header("Authorization", bearer(ana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenExpo\":\"qualquer-coisa\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registrarOMesmoTokenDeveSerIdempotenteETransferirParaOUsuarioAtual() throws Exception {
        registrarDispositivo(ana, TOKEN_EXPO);
        registrarDispositivo(ana, TOKEN_EXPO);
        assertThat(dispositivoRepository.findByUsuarioId(ana.getId())).hasSize(1);

        // aparelho trocou de conta
        registrarDispositivo(bruno, TOKEN_EXPO);
        assertThat(dispositivoRepository.findByUsuarioId(ana.getId())).isEmpty();
        assertThat(dispositivoRepository.findByUsuarioId(bruno.getId())).hasSize(1);
    }

    @Test
    void naoDeveRemoverDispositivoDeOutroUsuario() throws Exception {
        registrarDispositivo(ana, TOKEN_EXPO);

        mockMvc.perform(delete("/api/v1/dispositivos").header("Authorization", bearer(bruno))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tokenExpo\":\"" + TOKEN_EXPO + "\"}"))
                .andExpect(status().isOk());
        assertThat(dispositivoRepository.findByUsuarioId(ana.getId())).hasSize(1);

        mockMvc.perform(delete("/api/v1/dispositivos").header("Authorization", bearer(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tokenExpo\":\"" + TOKEN_EXPO + "\"}"))
                .andExpect(status().isOk());
        assertThat(dispositivoRepository.findByUsuarioId(ana.getId())).isEmpty();
    }

    @Test
    void naoDeveAtivarTelegramSemVinculo() throws Exception {
        mockMvc.perform(put("/api/v1/notificacoes/preferencias").header("Authorization", bearer(ana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"canalPush\":true,\"canalTelegram\":true,\"incluirAtencao\":false,\"horarioEnvio\":\"09:30\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deveAtualizarPreferencias() throws Exception {
        mockMvc.perform(put("/api/v1/notificacoes/preferencias").header("Authorization", bearer(ana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"canalPush\":false,\"canalTelegram\":false,\"incluirAtencao\":true,\"horarioEnvio\":\"09:30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.canalPush").value(false))
                .andExpect(jsonPath("$.dados.incluirAtencao").value(true))
                .andExpect(jsonPath("$.dados.horarioEnvio").value("09:30:00"));
    }

    @Test
    void preferenciasDevemSerIndividuais() throws Exception {
        mockMvc.perform(put("/api/v1/notificacoes/preferencias").header("Authorization", bearer(ana))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"canalPush\":false,\"canalTelegram\":false,\"incluirAtencao\":true,\"horarioEnvio\":\"10:00\"}"));

        mockMvc.perform(get("/api/v1/notificacoes/preferencias").header("Authorization", bearer(bruno)))
                .andExpect(jsonPath("$.dados.canalPush").value(true))
                .andExpect(jsonPath("$.dados.horarioEnvio").value("08:00:00"));
    }

    @Test
    void fluxoCompletoDeVinculoComTelegram() throws Exception {
        String codigo = gerarCodigo(ana);
        assertThat(codigo).hasSize(8).matches("[A-HJ-NP-Z2-9]{8}");

        String resposta = botService.responder(555L, "/vincular " + codigo.toLowerCase());
        assertThat(resposta).contains("Vinculado").contains("Ana");

        PreferenciaNotificacao pref = preferenciaRepository.findByUsuarioId(ana.getId()).orElseThrow();
        assertThat(pref.getTelegramChatId()).isEqualTo(555L);
        assertThat(pref.isCanalTelegram()).isTrue();

        // o código é de uso único
        assertThat(botService.responder(777L, "/vincular " + codigo)).contains("inválido");

        // e agora o canal pode ser ativado/mantido pelas preferências
        mockMvc.perform(get("/api/v1/notificacoes/preferencias").header("Authorization", bearer(ana)))
                .andExpect(jsonPath("$.dados.telegramVinculado").value(true))
                .andExpect(jsonPath("$.dados.canalTelegram").value(true));
    }

    @Test
    void codigoExpiradoOuInexistenteDeveSerRecusado() throws Exception {
        String codigo = gerarCodigo(ana);
        var salvo = codigoRepository.findByCodigoAndUsadoFalse(codigo).orElseThrow();
        salvo.setExpiraEm(LocalDateTime.now(clock).minusMinutes(1));
        codigoRepository.save(salvo);

        assertThat(botService.responder(1L, "/vincular " + codigo)).contains("inválido");
        assertThat(botService.responder(1L, "/vincular ZZZZZZZZ")).contains("inválido");
        assertThat(botService.responder(1L, "/vincular")).contains("Informe o código");
    }

    @Test
    void novoCodigoDeveInvalidarOAnterior() throws Exception {
        String primeiro = gerarCodigo(ana);
        String segundo = gerarCodigo(ana);

        assertThat(botService.responder(1L, "/vincular " + primeiro)).contains("inválido");
        assertThat(botService.responder(1L, "/vincular " + segundo)).contains("Vinculado");
    }

    @Test
    void chatSoPodePertencerAUmaContaPorVez() throws Exception {
        botService.responder(900L, "/vincular " + gerarCodigo(ana));
        botService.responder(900L, "/vincular " + gerarCodigo(bruno));

        assertThat(preferenciaRepository.findByUsuarioId(ana.getId()).orElseThrow().telegramVinculado()).isFalse();
        assertThat(preferenciaRepository.findByUsuarioId(ana.getId()).orElseThrow().isCanalTelegram()).isFalse();
        assertThat(preferenciaRepository.findByUsuarioId(bruno.getId()).orElseThrow().getTelegramChatId()).isEqualTo(900L);
    }

    @Test
    void desvincularPeloBotEPelaApiDeveLimparOVinculo() throws Exception {
        botService.responder(321L, "/vincular " + gerarCodigo(ana));
        assertThat(botService.responder(321L, "/desvincular")).contains("não receberá");
        assertThat(preferenciaRepository.findByUsuarioId(ana.getId()).orElseThrow().telegramVinculado()).isFalse();
        assertThat(botService.responder(321L, "/desvincular")).contains("não está vinculado");

        botService.responder(321L, "/vincular " + gerarCodigo(ana));
        mockMvc.perform(delete("/api/v1/notificacoes/telegram/vinculo").header("Authorization", bearer(ana)))
                .andExpect(status().isOk());
        assertThat(preferenciaRepository.findByUsuarioId(ana.getId()).orElseThrow().telegramVinculado()).isFalse();
    }

    @Test
    void botDeveResponderAjudaEIgnorarSufixoDoBot() {
        assertThat(botService.responder(1L, "/start")).contains("/vincular");
        assertThat(botService.responder(1L, "oi")).contains("/vincular");
        assertThat(botService.responder(1L, "/vincular@meu_bot")).contains("Informe o código");
        assertThat(botService.responder(1L, "   ")).isNull();
        assertThat(botService.responder(1L, null)).isNull();
    }

    @Test
    void testeDeveUsarCanaisAtivosEReportarFalhas() throws Exception {
        registrarDispositivo(ana, TOKEN_EXPO);
        botService.responder(555L, "/vincular " + gerarCodigo(ana));
        when(expoPushClient.enviar(anyList())).thenReturn(List.of(new ResultadoPush(TOKEN_EXPO, true, false)));
        when(telegramClient.enviarMensagem(anyLong(), anyString())).thenReturn(false);

        mockMvc.perform(post("/api/v1/notificacoes/teste").header("Authorization", bearer(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.enviados[0]").value("PUSH"))
                .andExpect(jsonPath("$.dados.falhas[0]").value("TELEGRAM"));
    }

    @Test
    void dispositivoRecusadoPeloExpoDeveSerRemovido() throws Exception {
        registrarDispositivo(ana, TOKEN_EXPO);
        when(expoPushClient.enviar(anyList())).thenReturn(List.of(new ResultadoPush(TOKEN_EXPO, false, true)));

        mockMvc.perform(post("/api/v1/notificacoes/teste").header("Authorization", bearer(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.falhas[0]").value("PUSH"));

        assertThat(dispositivoRepository.findByTokenExpo(TOKEN_EXPO)).isEmpty();
    }
}
