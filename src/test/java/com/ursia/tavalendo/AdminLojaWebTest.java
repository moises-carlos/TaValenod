package com.ursia.tavalendo;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Visão do ADMIN sobre as lojas: painel geral e dados de uma loja pela URL, sem misturar lojas,
 * e sem acesso para quem não é ADMIN.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class AdminLojaWebTest {

    private static final String SENHA = "senha-forte-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private PasswordEncoder passwordEncoder;

    private Estabelecimento lojaA;
    private Estabelecimento lojaB;
    private Usuario admin;
    private Usuario gerenteA;
    private Produto vencidoA;
    private Produto produtoB;

    @BeforeEach
    void preparar() {
        lojaA = estabelecimentoRepository.save(Estabelecimento.builder().nome("Loja A Admin").cnpj("93000000000001")
                .assinaturaVenceEm(LocalDate.now().plusDays(3)).build());
        lojaB = estabelecimentoRepository.save(Estabelecimento.builder().nome("Loja B Admin").cnpj("93000000000002")
                .situacaoAssinatura(SituacaoAssinatura.SUSPENSA).build());
        admin = usuarioRepository.save(Usuario.builder().nome("Admin").email("admin.lojas@teste.com")
                .senha(passwordEncoder.encode(SENHA)).role(Role.ADMIN).build());
        gerenteA = usuarioRepository.save(Usuario.builder().nome("Gerente A").email("gerente.a.admin@teste.com")
                .senha(passwordEncoder.encode(SENHA)).role(Role.GERENTE).estabelecimento(lojaA).build());

        vencidoA = produto(lojaA, "Leite vencido", 4, SituacaoValidade.VENCIDO, -2, "3.00");
        produto(lojaA, "Arroz", 10, SituacaoValidade.OK, 200, "5.00");
        produtoB = produto(lojaB, "Café da B", 2, SituacaoValidade.CRITICO, 3, "10.00");

        movimentacaoBaixaRepository.save(MovimentacaoBaixa.builder().estabelecimentoId(lojaA.getId())
                .produtoId(vencidoA.getId()).produtoNome("Leite vencido").categoria("Laticínios").quantidade(2)
                .motivo(MotivoBaixa.DESCARTADO).dataBaixa(LocalDate.now()).precoCustoUnitario(new BigDecimal("3.00"))
                .build());
    }

    private Produto produto(Estabelecimento loja, String nome, int qtd, SituacaoValidade s, int dias, String custo) {
        return produtoRepository.save(Produto.builder().nome(nome).categoria("Cat").quantidade(qtd)
                .dataValidade(LocalDate.now().plusDays(dias)).situacaoValidade(s).estabelecimento(loja)
                .precoCusto(new BigDecimal(custo)).build());
    }

    private String bearer(Usuario u) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(u.getEmail(), u.getRole().name());
    }

    private String base(Estabelecimento loja) {
        return "/api/v1/admin/estabelecimentos/" + loja.getId();
    }

    @Test
    void adminVeDashboardEProdutosDaLojaPelaUrl() throws Exception {
        mockMvc.perform(get(base(lojaA) + "/dashboard").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.totalProdutos").value(2))
                .andExpect(jsonPath("$.dados.vencidos").value(1))
                .andExpect(jsonPath("$.dados.valorEmRisco").value(12.0));

        mockMvc.perform(get(base(lojaA) + "/produtos").param("situacao", "VENCIDO")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].nome").value("Leite vencido"));

        mockMvc.perform(get(base(lojaA) + "/produtos/{pid}", vencidoA.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.estabelecimentoId").value(lojaA.getId()));
    }

    @Test
    void produtoDeOutraLojaNaoApareceNaUrlDaLojaErrada() throws Exception {
        mockMvc.perform(get(base(lojaA) + "/produtos/{pid}", produtoB.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get(base(lojaB) + "/produtos").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].nome").value("Café da B"));
    }

    @Test
    void adminVeAlertasHistoricoEPerdasDaLoja() throws Exception {
        mockMvc.perform(get(base(lojaA) + "/alertas").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.length()").value(1));

        mockMvc.perform(get(base(lojaA) + "/historico").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].motivo").value("DESCARTADO"));

        mockMvc.perform(get(base(lojaA) + "/relatorios/perdas").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.valorTotalPerdido").value(6.0));

        mockMvc.perform(get(base(lojaB) + "/historico").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(0));
    }

    @Test
    void lojaInexistenteOuExcluidaRespondeNaoEncontrado() throws Exception {
        mockMvc.perform(get("/api/v1/admin/estabelecimentos/999999/dashboard").header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());

        lojaB.setAtivo(false);
        estabelecimentoRepository.save(lojaB);
        mockMvc.perform(get(base(lojaB) + "/produtos").header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void somenteAdminAcessaAsLojasPelaUrl() throws Exception {
        mockMvc.perform(get(base(lojaA) + "/produtos").header("Authorization", bearer(gerenteA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/painel").header("Authorization", bearer(gerenteA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void painelConsolidaAsLojasComAssinaturaEPerdas() throws Exception {
        String lojaAJson = "$.dados.lojas[?(@.id == " + lojaA.getId() + ")]";
        String lojaBJson = "$.dados.lojas[?(@.id == " + lojaB.getId() + ")]";

        mockMvc.perform(get("/api/v1/admin/painel").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.totalLojas").value(greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.dados.assinaturasSuspensas").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.dados.assinaturasVencendo").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.dados.produtos.total").value(greaterThanOrEqualTo(3)))
                // Dinheiro só por loja: não há soma geral de valores.
                .andExpect(jsonPath("$.dados.valorPerdido").doesNotExist())
                .andExpect(jsonPath("$.dados.validade").doesNotExist())
                .andExpect(jsonPath(lojaAJson + ".validade.valorEmRisco").value(12.0))
                .andExpect(jsonPath(lojaAJson + ".validade.totalProdutos").value(2))
                .andExpect(jsonPath(lojaAJson + ".validade.vencidos").value(1))
                .andExpect(jsonPath(lojaAJson + ".diasParaVencimento").value(3))
                .andExpect(jsonPath(lojaAJson + ".unidadesDescartadas").value(2))
                .andExpect(jsonPath(lojaAJson + ".valorPerdido").value(6.0))
                .andExpect(jsonPath(lojaAJson + ".parada").value(false))
                .andExpect(jsonPath(lojaBJson + ".situacaoAssinatura").value("SUSPENSA"))
                .andExpect(jsonPath(lojaBJson + ".validade.critico").value(1));
    }
}
