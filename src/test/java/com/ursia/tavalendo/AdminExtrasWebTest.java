package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.admin.repository.LembreteAssinaturaRepository;
import com.ursia.tavalendo.modules.admin.service.LembreteAssinaturaService;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fase 4: lembretes automáticos de cobrança (só para o gerente, uma vez por etapa), alertas do
 * ADMIN e exportações em CSV.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class AdminExtrasWebTest {

    private static final String SENHA = "senha-forte-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    @Autowired private LembreteAssinaturaRepository lembreteRepository;
    @Autowired private LembreteAssinaturaService lembreteService;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private ExpoPushClient expoPushClient;
    @MockitoBean private TelegramClient telegramClient;

    private Estabelecimento vencendo;
    private Estabelecimento atrasada;
    private Estabelecimento suspensa;
    private Usuario admin;
    private Usuario gerente;
    private Usuario operador;

    @BeforeEach
    void preparar() {
        LocalDate hoje = LocalDate.now();
        vencendo = loja("Loja Vencendo Extras", "95000000000001", hoje.plusDays(2), SituacaoAssinatura.ATIVA);
        atrasada = loja("Loja Atrasada Extras", "95000000000002", hoje.minusDays(8), SituacaoAssinatura.ATIVA);
        suspensa = loja("Loja Suspensa Extras", "95000000000003", hoje.minusDays(8), SituacaoAssinatura.SUSPENSA);
        admin = usuario("admin.extras@teste.com", Role.ADMIN, null);
        gerente = usuario("gerente.extras@teste.com", Role.GERENTE, vencendo);
        operador = usuario("operador.extras@teste.com", Role.OPERADOR, vencendo);
        usuario("gerente.atrasada@teste.com", Role.GERENTE, atrasada);
        usuario("gerente.suspensa@teste.com", Role.GERENTE, suspensa);

        Produto leite = produtoRepository.save(Produto.builder().nome("Leite; integral").categoria("Laticínios")
                .quantidade(3).dataValidade(hoje.plusDays(5)).situacaoValidade(SituacaoValidade.CRITICO)
                .estabelecimento(vencendo).precoCusto(new BigDecimal("4.50")).build());
        movimentacaoBaixaRepository.save(MovimentacaoBaixa.builder().estabelecimentoId(vencendo.getId())
                .produtoId(leite.getId()).produtoNome("=Leite antigo").categoria("Laticínios").quantidade(2)
                .motivo(MotivoBaixa.DESCARTADO).dataBaixa(hoje.minusDays(1)).precoCustoUnitario(new BigDecimal("4.50"))
                .build());
    }

    private Estabelecimento loja(String nome, String cnpj, LocalDate vence, SituacaoAssinatura situacao) {
        return estabelecimentoRepository.save(Estabelecimento.builder().nome(nome).cnpj(cnpj)
                .assinaturaVenceEm(vence).situacaoAssinatura(situacao).build());
    }

    private Usuario usuario(String email, Role role, Estabelecimento loja) {
        return usuarioRepository.save(Usuario.builder().nome(email).email(email)
                .senha(passwordEncoder.encode(SENHA)).role(role).estabelecimento(loja).build());
    }

    private String bearer(Usuario u) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(u.getEmail(), u.getRole().name());
    }

    @Test
    void lembreteDeCobrancaVaiSoParaOGerenteUmaVezPorEtapa() throws Exception {
        lembreteService.enviarLembretes();

        assertThat(lembreteRepository.existsByEstabelecimentoIdAndVencimentoAndEtapa(
                vencendo.getId(), vencendo.getAssinaturaVenceEm(), "ANTES")).isTrue();
        // Com 8 dias de atraso sai só a etapa de 7 dias, não a de 3.
        assertThat(lembreteRepository.existsByEstabelecimentoIdAndVencimentoAndEtapa(
                atrasada.getId(), atrasada.getAssinaturaVenceEm(), "ATRASO_7")).isTrue();
        assertThat(lembreteRepository.existsByEstabelecimentoIdAndVencimentoAndEtapa(
                atrasada.getId(), atrasada.getAssinaturaVenceEm(), "ATRASO_3")).isFalse();
        // Loja suspensa não recebe lembrete.
        assertThat(lembreteRepository.findAll()).noneMatch(l -> l.getEstabelecimentoId().equals(suspensa.getId()));

        mockMvc.perform(get("/api/v1/notificacoes").header("Authorization", bearer(gerente)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].categoria").value("ASSINATURA"))
                .andExpect(jsonPath("$.dados.content[0].titulo").value("Mensalidade vence em breve"));
        mockMvc.perform(get("/api/v1/notificacoes").header("Authorization", bearer(operador)))
                .andExpect(jsonPath("$.dados.content.length()").value(0));

        long antes = lembreteRepository.count();
        lembreteService.enviarLembretes();
        assertThat(lembreteRepository.count()).isEqualTo(antes);
        mockMvc.perform(get("/api/v1/notificacoes").header("Authorization", bearer(gerente)))
                .andExpect(jsonPath("$.dados.content.length()").value(1));
    }

    @Test
    void adminVeAlertasDeAssinaturaELojaParada() throws Exception {
        mockMvc.perform(get("/api/v1/admin/alertas").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados[?(@.estabelecimentoId == " + atrasada.getId()
                        + " && @.tipo == 'ASSINATURA_VENCIDA')].gravidade").value("ALTA"))
                .andExpect(jsonPath("$.dados[?(@.estabelecimentoId == " + vencendo.getId()
                        + " && @.tipo == 'ASSINATURA_VENCENDO')]").isNotEmpty())
                .andExpect(jsonPath("$.dados[?(@.estabelecimentoId == " + atrasada.getId()
                        + " && @.tipo == 'LOJA_PARADA')]").isNotEmpty())
                .andExpect(jsonPath("$.dados[?(@.estabelecimentoId == " + suspensa.getId() + ")]").isEmpty());

        mockMvc.perform(get("/api/v1/admin/alertas").header("Authorization", bearer(gerente)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminExportaLojasProdutosEBaixasEmCsv() throws Exception {
        String lojas = mockMvc.perform(get("/api/v1/admin/exportar/lojas").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"lojas.csv\""))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(lojas).contains("Loja;CNPJ;Assinatura").contains("Loja Atrasada Extras;95000000000002;Vencida");

        String produtos = mockMvc.perform(get("/api/v1/admin/estabelecimentos/{id}/produtos/exportar", vencendo.getId())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        // Texto com ";" vai entre aspas; decimal com vírgula.
        assertThat(produtos).contains("\"Leite; integral\";Laticínios").contains(";Crítico;4,50;");

        String baixas = mockMvc.perform(get("/api/v1/admin/estabelecimentos/{id}/relatorios/perdas/exportar",
                        vencendo.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        // Nome começando com "=" é neutralizado (CSV injection).
        assertThat(baixas).contains("'=Leite antigo").contains("DESCARTADO;2;4,50;9,00");
    }
}
