package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.notificacao.model.DispositivoPush;
import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;
import com.ursia.tavalendo.modules.notificacao.repository.DispositivoPushRepository;
import com.ursia.tavalendo.modules.notificacao.repository.PreferenciaNotificacaoRepository;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.MensagemPush;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.ResultadoPush;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Notificações do ADMIN com níveis: assinatura só para o gerente, produto para a loja toda,
 * caixa de entrada por usuário e entrega por push e Telegram conforme as preferências.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class AdminNotificacaoWebTest {

    private static final String SENHA = "senha-forte-123";
    private static final String TOKEN_OPERADOR = "ExponentPushToken[operador-a]";

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private DispositivoPushRepository dispositivoPushRepository;
    @Autowired private PreferenciaNotificacaoRepository preferenciaRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private ExpoPushClient expoPushClient;
    @MockitoBean private TelegramClient telegramClient;

    private Estabelecimento lojaA;
    private Estabelecimento lojaB;
    private Usuario admin;
    private Usuario gerenteA;
    private Usuario operadorA;
    private Usuario operadorB;
    private Produto vencidoA;
    private Produto produtoB;

    @BeforeEach
    void preparar() {
        lojaA = estabelecimentoRepository.save(Estabelecimento.builder().nome("Loja A Notif").cnpj("94000000000001").build());
        lojaB = estabelecimentoRepository.save(Estabelecimento.builder().nome("Loja B Notif").cnpj("94000000000002").build());
        admin = usuario("admin.notif@teste.com", Role.ADMIN, null);
        gerenteA = usuario("gerente.a.notif@teste.com", Role.GERENTE, lojaA);
        operadorA = usuario("operador.a.notif@teste.com", Role.OPERADOR, lojaA);
        operadorB = usuario("operador.b.notif@teste.com", Role.OPERADOR, lojaB);

        // Gerente só pelo Telegram; operador da A com um aparelho para push.
        preferenciaRepository.save(PreferenciaNotificacao.builder().usuario(gerenteA).canalPush(true)
                .canalTelegram(true).telegramChatId(777L).atualizadoEm(LocalDateTime.now()).build());
        dispositivoPushRepository.save(DispositivoPush.builder().usuario(operadorA).tokenExpo(TOKEN_OPERADOR)
                .plataforma("android").criadoEm(LocalDateTime.now()).build());

        vencidoA = produto(lojaA, "Iogurte vencido", -1, SituacaoValidade.VENCIDO);
        produto(lojaA, "Arroz", 200, SituacaoValidade.OK);
        produtoB = produto(lojaB, "Café da B", 3, SituacaoValidade.CRITICO);

        when(expoPushClient.enviar(anyList())).thenAnswer(inv -> {
            List<MensagemPush> mensagens = inv.getArgument(0);
            return mensagens.stream().map(m -> new ResultadoPush(m.token(), true, false)).toList();
        });
        when(telegramClient.enviarMensagem(anyLong(), anyString())).thenReturn(true);
    }

    private Usuario usuario(String email, Role role, Estabelecimento loja) {
        return usuarioRepository.save(Usuario.builder().nome(email).email(email)
                .senha(passwordEncoder.encode(SENHA)).role(role).estabelecimento(loja).build());
    }

    private Produto produto(Estabelecimento loja, String nome, int dias, SituacaoValidade s) {
        return produtoRepository.save(Produto.builder().nome(nome).categoria("Cat").quantidade(3)
                .dataValidade(LocalDate.now().plusDays(dias)).situacaoValidade(s).estabelecimento(loja)
                .precoCusto(new BigDecimal("2.00")).build());
    }

    private String bearer(Usuario u) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(u.getEmail(), u.getRole().name());
    }

    private String json(String tipo, String categoria, List<Long> lojas, String titulo, String mensagem, List<Long> produtos) {
        return "{\"tipo\":\"" + tipo + "\""
                + (categoria != null ? ",\"categoria\":\"" + categoria + "\"" : "")
                + ",\"estabelecimentoIds\":" + lojas
                + (titulo != null ? ",\"titulo\":\"" + titulo + "\"" : "")
                + (mensagem != null ? ",\"mensagem\":\"" + mensagem + "\"" : "")
                + (produtos != null ? ",\"produtoIds\":" + produtos : "")
                + "}";
    }

    @Test
    void cobrancaChegaSoAoGerenteELojaSemGerenteFicaDeFora() throws Exception {
        mockMvc.perform(post("/api/v1/admin/notificacoes").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("MENSAGEM", "ASSINATURA", List.of(lojaA.getId(), lojaB.getId()),
                                "Fatura em atraso", "Sua fatura venceu há 10 dias.", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.enviadas.length()").value(1))
                .andExpect(jsonPath("$.dados.enviadas[0].estabelecimentoId").value(lojaA.getId()))
                .andExpect(jsonPath("$.dados.enviadas[0].destinatarios").value(1))
                .andExpect(jsonPath("$.dados.enviadas[0].telegramEnviados").value(1))
                .andExpect(jsonPath("$.dados.enviadas[0].pushEnviados").value(0))
                .andExpect(jsonPath("$.dados.ignoradas.length()").value(1))
                .andExpect(jsonPath("$.dados.ignoradas[0].estabelecimentoId").value(lojaB.getId()))
                .andExpect(jsonPath("$.dados.ignoradas[0].motivoIgnorada").value(containsString("gerente")));

        mockMvc.perform(get("/api/v1/notificacoes").header("Authorization", bearer(gerenteA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].categoria").value("ASSINATURA"))
                .andExpect(jsonPath("$.dados.content[0].lida").value(false));
        mockMvc.perform(get("/api/v1/notificacoes").header("Authorization", bearer(operadorA)))
                .andExpect(jsonPath("$.dados.content.length()").value(0));
        // O gerente não tem aparelho: nada de push.
        verify(expoPushClient, never()).enviar(anyList());
    }

    @Test
    void resumoDeValidadeVaiParaALojaTodaComLeituraPorUsuario() throws Exception {
        mockMvc.perform(post("/api/v1/admin/notificacoes").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("RESUMO_VALIDADE", null, List.of(lojaA.getId()), null, null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.enviadas[0].categoria").value("PRODUTO"))
                .andExpect(jsonPath("$.dados.enviadas[0].destinatarios").value(2))
                .andExpect(jsonPath("$.dados.enviadas[0].pushEnviados").value(1))
                .andExpect(jsonPath("$.dados.enviadas[0].mensagem").value(containsString("Iogurte vencido")));

        mockMvc.perform(get("/api/v1/notificacoes/nao-lidas").header("Authorization", bearer(operadorA)))
                .andExpect(jsonPath("$.dados.total").value(1));
        String id = com.jayway.jsonpath.JsonPath.read(mockMvc.perform(get("/api/v1/notificacoes")
                        .header("Authorization", bearer(operadorA)))
                .andReturn().getResponse().getContentAsString(), "$.dados.content[0].id").toString();

        // Outro usuário não marca a notificação de quem não é destinatário dela.
        mockMvc.perform(put("/api/v1/notificacoes/" + id + "/lida").header("Authorization", bearer(operadorB)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/notificacoes/" + id + "/lida").header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notificacoes/nao-lidas").header("Authorization", bearer(operadorA)))
                .andExpect(jsonPath("$.dados.total").value(0));
        mockMvc.perform(get("/api/v1/notificacoes/nao-lidas").header("Authorization", bearer(gerenteA)))
                .andExpect(jsonPath("$.dados.total").value(1));

        mockMvc.perform(get("/api/v1/admin/notificacoes").param("estabelecimentoId", lojaA.getId().toString())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].lidas").value(1));
        mockMvc.perform(get("/api/v1/admin/acoes").param("acao", "NOTIFICACAO_ENVIADA")
                        .param("estabelecimentoId", lojaA.getId().toString())
                        .header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.dados.content.length()").value(1));
    }

    @Test
    void avisoDeProdutosExigeProdutosDaPropriaLojaEUmaLojaSo() throws Exception {
        mockMvc.perform(post("/api/v1/admin/notificacoes").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("PRODUTOS", null, List.of(lojaA.getId()), null, "Retirar da gôndola hoje.",
                                List.of(vencidoA.getId()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.enviadas[0].titulo").value("1 produto precisa de atenção"))
                .andExpect(jsonPath("$.dados.enviadas[0].quantidadeProdutos").value(1))
                .andExpect(jsonPath("$.dados.enviadas[0].mensagem").value(containsString("Retirar da gôndola")));

        mockMvc.perform(post("/api/v1/admin/notificacoes").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("PRODUTOS", null, List.of(lojaA.getId()), null, null, List.of(produtoB.getId()))))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/admin/notificacoes").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("PRODUTOS", null, List.of(lojaA.getId(), lojaB.getId()), null, null,
                                List.of(vencidoA.getId()))))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(post("/api/v1/admin/notificacoes").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("RESUMO_VALIDADE", "ASSINATURA", List.of(lojaA.getId()), null, null, null)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void previaNaoGravaNadaESoAdminEnvia() throws Exception {
        mockMvc.perform(post("/api/v1/admin/notificacoes/previa").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("MENSAGEM", "COMUNICADO", List.of(lojaA.getId(), lojaB.getId()),
                                "Manutenção", "O app fica fora do ar domingo às 2h.", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.totalDestinatarios").value(3))
                .andExpect(jsonPath("$.dados.lojas.length()").value(2));
        mockMvc.perform(get("/api/v1/admin/notificacoes").param("estabelecimentoId", lojaA.getId().toString())
                        .header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.dados.content.length()").value(0));

        mockMvc.perform(post("/api/v1/admin/notificacoes").header("Authorization", bearer(gerenteA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("MENSAGEM", "COMUNICADO", List.of(lojaA.getId()), "x", "y", null)))
                .andExpect(status().isForbidden());
    }
}
