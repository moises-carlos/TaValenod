package com.ursia.tavalendo;

import com.jayway.jsonpath.JsonPath;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.MovimentacaoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.MovimentacaoBaixaRepository;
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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fase 5: redes, papel GERENTE_REDE, consolidados, exportação CSV e transferências entre lojas.
 * Cenário: rede 1 (lojas L1 e L2), rede 2 (loja L3) e uma loja sem rede (L4).
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class RedeWebTest {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    @Autowired private MockMvc mockMvc;
    @Autowired private RedeRepository redeRepository;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private MovimentacaoBaixaRepository movimentacaoBaixaRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;
    @Autowired private PasswordEncoder passwordEncoder;

    private Rede rede1;
    private Rede rede2;
    private Estabelecimento l1;
    private Estabelecimento l2;
    private Estabelecimento l3;
    private Estabelecimento l4;
    private Usuario admin;
    private Usuario gr1;
    private Usuario gr2;
    private Usuario gerenteL1;
    private Usuario operadorL1;

    @BeforeEach
    void preparar() {
        rede1 = redeRepository.save(Rede.builder().nome("Rede Sol").build());
        rede2 = redeRepository.save(Rede.builder().nome("Rede Lua").build());
        l1 = loja("Sol Centro", "50000000000001", rede1);
        l2 = loja("=SOMA(A1)", "50000000000002", rede1);
        l3 = loja("Lua Norte", "50000000000003", rede2);
        l4 = loja("Avulsa", "50000000000004", null);

        admin = usuario("admin.rede@teste.com", Role.ADMIN, null, null);
        gr1 = usuario("gr1@teste.com", Role.GERENTE_REDE, null, rede1);
        gr2 = usuario("gr2@teste.com", Role.GERENTE_REDE, null, rede2);
        gerenteL1 = usuario("gerente.l1@teste.com", Role.GERENTE, l1, null);
        operadorL1 = usuario("op.l1@teste.com", Role.OPERADOR, l1, null);
    }

    private Estabelecimento loja(String nome, String cnpj, Rede rede) {
        return estabelecimentoRepository.save(Estabelecimento.builder().nome(nome).cnpj(cnpj).rede(rede).build());
    }

    private Usuario usuario(String email, Role role, Estabelecimento loja, Rede rede) {
        return usuarioRepository.save(Usuario.builder().nome(email).email(email)
                .senha(passwordEncoder.encode("senha-forte-1")).role(role).estabelecimento(loja).rede(rede).build());
    }

    private String bearer(Usuario u) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(u.getEmail(), u.getRole().name());
    }

    private Produto produto(Estabelecimento loja, String nome, int qtd, SituacaoValidade s, int dias, String custo) {
        return produtoRepository.save(Produto.builder().nome(nome).categoria("Cat").quantidade(qtd)
                .dataValidade(LocalDate.now().plusDays(dias)).situacaoValidade(s).estabelecimento(loja)
                .precoCusto(custo != null ? new BigDecimal(custo) : null).build());
    }

    private void movimentacao(Estabelecimento loja, MotivoBaixa motivo, int qtd, String custo) {
        movimentacaoBaixaRepository.save(MovimentacaoBaixa.builder().estabelecimentoId(loja.getId()).produtoId(1L)
                .produtoNome("P").categoria("Cat").quantidade(qtd).motivo(motivo).dataBaixa(LocalDate.now())
                .precoCustoUnitario(custo != null ? new BigDecimal(custo) : null).build());
    }

    private String transferir(Usuario u, Long produtoId, Long destinoId, int qtd, int statusEsperado) throws Exception {
        return mockMvc.perform(post("/api/v1/redes/minha/transferencias").header("Authorization", bearer(u))
                        .contentType(JSON)
                        .content("{\"produtoId\":" + produtoId + ",\"estabelecimentoDestinoId\":" + destinoId
                                + ",\"quantidade\":" + qtd + "}"))
                .andExpect(status().is(statusEsperado))
                .andReturn().getResponse().getContentAsString();
    }

    // ---------- administração ----------

    @Test
    void somenteAdminAdministraRedes() throws Exception {
        for (Usuario u : new Usuario[]{gr1, gerenteL1, operadorL1}) {
            mockMvc.perform(post("/api/v1/redes").header("Authorization", bearer(u)).contentType(JSON)
                            .content("{\"nome\":\"Nova\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/redes").header("Authorization", bearer(u))).andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/redes/{id}", rede2.getId()).header("Authorization", bearer(u)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/redes/{id}/estabelecimentos/{e}", rede1.getId(), l4.getId())
                            .header("Authorization", bearer(u)))
                    .andExpect(status().isForbidden());
        }
        assertThat(l4.getRede()).isNull();
    }

    @Test
    void adminCriaRedeEVinculaLojas() throws Exception {
        String resposta = mockMvc.perform(post("/api/v1/redes").header("Authorization", bearer(admin))
                        .contentType(JSON).content("{\"nome\":\"  Rede Nova  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.nome").value("Rede Nova"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(resposta, "$.dados.id");

        mockMvc.perform(post("/api/v1/redes/{id}/estabelecimentos/{e}", id, l4.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.estabelecimentos.length()").value(1))
                .andExpect(jsonPath("$.dados.estabelecimentos[0].nome").value("Avulsa"));

        mockMvc.perform(delete("/api/v1/redes/{id}/estabelecimentos/{e}", id, l4.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.estabelecimentos.length()").value(0));
    }

    @Test
    void naoDeveVincularLojaDeOutraRedeNemDesvincularLojaAlheia() throws Exception {
        mockMvc.perform(post("/api/v1/redes/{id}/estabelecimentos/{e}", rede2.getId(), l1.getId())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(delete("/api/v1/redes/{id}/estabelecimentos/{e}", rede2.getId(), l1.getId())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/v1/redes/{id}", 999999).header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCriaGerenteDeRedeComValidacoes() throws Exception {
        String corpo = "{\"nome\":\"Novo GR\",\"email\":\"novo.gr@teste.com\",\"senha\":\"senha-forte-1\",\"redeId\":" + rede1.getId() + "}";
        mockMvc.perform(post("/api/v1/usuarios/gerente-rede").header("Authorization", bearer(admin)).contentType(JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.role").value("GERENTE_REDE"))
                .andExpect(jsonPath("$.dados.redeId").value(rede1.getId().intValue()))
                .andExpect(jsonPath("$.dados.estabelecimentoId").doesNotExist());

        // e-mail repetido, rede inexistente, senha curta e papel sem permissão
        mockMvc.perform(post("/api/v1/usuarios/gerente-rede").header("Authorization", bearer(admin)).contentType(JSON).content(corpo))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(post("/api/v1/usuarios/gerente-rede").header("Authorization", bearer(admin)).contentType(JSON)
                        .content("{\"nome\":\"X\",\"email\":\"x1@teste.com\",\"senha\":\"senha-forte-1\",\"redeId\":999999}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/usuarios/gerente-rede").header("Authorization", bearer(admin)).contentType(JSON)
                        .content("{\"nome\":\"X\",\"email\":\"x2@teste.com\",\"senha\":\"curta\",\"redeId\":" + rede1.getId() + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/usuarios/gerente-rede").header("Authorization", bearer(gr1)).contentType(JSON).content(corpo))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/usuarios/gerente-rede").header("Authorization", bearer(gerenteL1)).contentType(JSON).content(corpo))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginDoGerenteDeRedeDeveInformarARede() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(JSON)
                        .content("{\"email\":\"gr1@teste.com\",\"senha\":\"senha-forte-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.role").value("GERENTE_REDE"))
                .andExpect(jsonPath("$.dados.redeId").value(rede1.getId().intValue()))
                .andExpect(jsonPath("$.dados.estabelecimentoId").doesNotExist());
    }

    // ---------- escopo e papéis ----------

    @Test
    void rotasMinhaSoParaGerenteDeRede() throws Exception {
        String[] rotas = {"/api/v1/redes/minha", "/api/v1/redes/minha/dashboard", "/api/v1/redes/minha/alertas",
                "/api/v1/redes/minha/relatorios/perdas", "/api/v1/redes/minha/dashboard/exportar",
                "/api/v1/redes/minha/relatorios/perdas/exportar", "/api/v1/redes/minha/transferencias"};
        for (String rota : rotas) {
            for (Usuario u : new Usuario[]{admin, gerenteL1, operadorL1}) {
                mockMvc.perform(get(rota).header("Authorization", bearer(u))).andExpect(status().isForbidden());
            }
            mockMvc.perform(get(rota)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(rota).header("Authorization", bearer(gr1))).andExpect(status().isOk());
        }
        Produto p = produto(l1, "Leite", 5, SituacaoValidade.CRITICO, 2, null);
        transferir(gerenteL1, p.getId(), l2.getId(), 1, 403);
        transferir(operadorL1, p.getId(), l2.getId(), 1, 403);
        transferir(admin, p.getId(), l2.getId(), 1, 403);
    }

    @Test
    void gerenteDeRedeVeApenasAsLojasDaPropriaRede() throws Exception {
        mockMvc.perform(get("/api/v1/redes/minha").header("Authorization", bearer(gr1)))
                .andExpect(jsonPath("$.dados.nome").value("Rede Sol"))
                .andExpect(jsonPath("$.dados.estabelecimentos.length()").value(2));
        mockMvc.perform(get("/api/v1/redes/minha").header("Authorization", bearer(gr2)))
                .andExpect(jsonPath("$.dados.nome").value("Rede Lua"))
                .andExpect(jsonPath("$.dados.estabelecimentos.length()").value(1))
                .andExpect(jsonPath("$.dados.estabelecimentos[0].nome").value("Lua Norte"));
    }

    @Test
    void gerenteDeRedeNaoUsaEndpointsDeUmaLojaNemVeLojaDeOutraRede() throws Exception {
        Produto p = produto(l1, "Leite", 5, SituacaoValidade.CRITICO, 2, null);

        // sem loja própria: os endpoints por loja não se aplicam
        mockMvc.perform(get("/api/v1/produtos").header("Authorization", bearer(gr1))).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/v1/produtos/{id}", p.getId()).header("Authorization", bearer(gr1))).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(post("/api/v1/produtos/{id}/baixa", p.getId()).header("Authorization", bearer(gr1))
                        .contentType(JSON).content("{\"motivo\":\"DESCARTADO\"}"))
                .andExpect(status().isUnprocessableEntity());

        // consulta de estabelecimento por id: lojas da própria rede sim, outras não
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}", l1.getId()).header("Authorization", bearer(gr1))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}", l2.getId()).header("Authorization", bearer(gr1))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}", l3.getId()).header("Authorization", bearer(gr1))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}", l4.getId()).header("Authorization", bearer(gr1))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/estabelecimentos").header("Authorization", bearer(gr1))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/estabelecimentos/{id}", l1.getId()).header("Authorization", bearer(gr1))).andExpect(status().isForbidden());
    }

    @Test
    void usuariosDeLojaNaoGanhamAcessoAosDadosDaRede() throws Exception {
        // o operador da L1 continua enxergando só a L1, mesmo havendo L2 na mesma rede
        Produto daL2 = produto(l2, "Só da L2", 5, SituacaoValidade.CRITICO, 2, null);
        mockMvc.perform(get("/api/v1/produtos/{id}", daL2.getId()).header("Authorization", bearer(operadorL1)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/estabelecimentos/{id}", l2.getId()).header("Authorization", bearer(operadorL1)))
                .andExpect(status().isNotFound());
    }

    // ---------- consolidados ----------

    @Test
    void dashboardConsolidadoSomaSomenteLojasDaRede() throws Exception {
        produto(l1, "Crítico", 10, SituacaoValidade.CRITICO, 2, "2.50");   // risco 25,00
        produto(l1, "Ok", 100, SituacaoValidade.OK, 200, "9.00");
        produto(l2, "Vencido", 4, SituacaoValidade.VENCIDO, -3, "5.00");   // risco 20,00
        produto(l2, "Atenção", 1, SituacaoValidade.ATENCAO, 20, null);
        produto(l3, "De outra rede", 50, SituacaoValidade.VENCIDO, -3, "100.00");
        produto(l4, "Sem rede", 50, SituacaoValidade.VENCIDO, -3, "100.00");
        Produto baixado = produto(l1, "Baixado", 9, SituacaoValidade.VENCIDO, -3, "50.00");
        baixado.setAtivo(false);
        produtoRepository.save(baixado);

        mockMvc.perform(get("/api/v1/redes/minha/dashboard").header("Authorization", bearer(gr1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.redeNome").value("Rede Sol"))
                .andExpect(jsonPath("$.dados.consolidado.totalProdutos").value(4))
                .andExpect(jsonPath("$.dados.consolidado.ok").value(1))
                .andExpect(jsonPath("$.dados.consolidado.atencao").value(1))
                .andExpect(jsonPath("$.dados.consolidado.critico").value(1))
                .andExpect(jsonPath("$.dados.consolidado.vencidos").value(1))
                .andExpect(jsonPath("$.dados.consolidado.valorEmRisco").value(45.0))
                .andExpect(jsonPath("$.dados.lojas.length()").value(2));

        mockMvc.perform(get("/api/v1/redes/minha/dashboard").header("Authorization", bearer(gr2)))
                .andExpect(jsonPath("$.dados.consolidado.totalProdutos").value(1))
                .andExpect(jsonPath("$.dados.consolidado.valorEmRisco").value(5000.0))
                .andExpect(jsonPath("$.dados.lojas.length()").value(1));
    }

    @Test
    void dashboardDeRedeSemLojasDeveSerVazio() throws Exception {
        Rede vazia = redeRepository.save(Rede.builder().nome("Rede Vazia").build());
        Usuario grVazio = usuario("gr.vazio@teste.com", Role.GERENTE_REDE, null, vazia);

        mockMvc.perform(get("/api/v1/redes/minha/dashboard").header("Authorization", bearer(grVazio)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.redeNome").value("Rede Vazia"))
                .andExpect(jsonPath("$.dados.consolidado.totalProdutos").value(0))
                .andExpect(jsonPath("$.dados.lojas.length()").value(0));
        mockMvc.perform(get("/api/v1/redes/minha/alertas").header("Authorization", bearer(grVazio)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dados.content.length()").value(0));
        mockMvc.perform(get("/api/v1/redes/minha/relatorios/perdas").header("Authorization", bearer(grVazio)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dados.valorTotalPerdido").value(0));
    }

    @Test
    void lojaDesativadaOuDesvinculadaSaiDoEscopo() throws Exception {
        produto(l1, "L1", 1, SituacaoValidade.CRITICO, 2, null);
        produto(l2, "L2", 1, SituacaoValidade.CRITICO, 2, null);
        l2.setAtivo(false);
        estabelecimentoRepository.save(l2);

        mockMvc.perform(get("/api/v1/redes/minha/dashboard").header("Authorization", bearer(gr1)))
                .andExpect(jsonPath("$.dados.lojas.length()").value(1))
                .andExpect(jsonPath("$.dados.consolidado.totalProdutos").value(1));
    }

    @Test
    void alertasConsolidadosTrazemSoLojasDaRedeEmOrdemDeValidade() throws Exception {
        produto(l1, "Crítico L1", 1, SituacaoValidade.CRITICO, 5, null);
        produto(l2, "Vencido L2", 1, SituacaoValidade.VENCIDO, -2, null);
        produto(l1, "Ok", 1, SituacaoValidade.OK, 100, null);
        produto(l3, "Vencido L3", 1, SituacaoValidade.VENCIDO, -9, null);

        mockMvc.perform(get("/api/v1/redes/minha/alertas").header("Authorization", bearer(gr1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(2))
                .andExpect(jsonPath("$.dados.content[0].produto.nome").value("Vencido L2"))
                .andExpect(jsonPath("$.dados.content[0].estabelecimentoNome").value("=SOMA(A1)"))
                .andExpect(jsonPath("$.dados.content[1].produto.nome").value("Crítico L1"));
    }

    @Test
    void perdasConsolidadasSomamSoDescartesDasLojasDaRede() throws Exception {
        movimentacao(l1, MotivoBaixa.DESCARTADO, 4, "2.50");      // 10,00
        movimentacao(l2, MotivoBaixa.DESCARTADO, 2, "5.00");      // 10,00
        movimentacao(l2, MotivoBaixa.DESCARTADO, 3, null);        // sem custo
        movimentacao(l1, MotivoBaixa.VENDIDO, 7, "1.00");         // não é perda
        movimentacao(l1, MotivoBaixa.TRANSFERIDO, 6, "1.00");     // não é perda
        movimentacao(l3, MotivoBaixa.DESCARTADO, 99, "9.00");     // outra rede

        mockMvc.perform(get("/api/v1/redes/minha/relatorios/perdas").header("Authorization", bearer(gr1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.valorTotalPerdido").value(20.0))
                .andExpect(jsonPath("$.dados.unidadesDescartadas").value(9))
                .andExpect(jsonPath("$.dados.unidadesDescartadasSemCusto").value(3))
                .andExpect(jsonPath("$.dados.porLoja.length()").value(2))
                .andExpect(jsonPath("$.dados.porMotivo.length()").value(3));
    }

    @Test
    void perdasComPeriodoInvertidoDevemSerRejeitadas() throws Exception {
        mockMvc.perform(get("/api/v1/redes/minha/relatorios/perdas").param("inicio", "2026-12-10").param("fim", "2026-12-01")
                        .header("Authorization", bearer(gr1)))
                .andExpect(status().isUnprocessableEntity());
    }

    // ---------- exportação ----------

    @Test
    void exportacaoCsvDeveSerSeguraEEstarFormatadaParaExcel() throws Exception {
        produto(l2, "Vencido", 4, SituacaoValidade.VENCIDO, -3, "5.00");
        movimentacao(l2, MotivoBaixa.DESCARTADO, 2, "5.00");

        byte[] dashboard = mockMvc.perform(get("/api/v1/redes/minha/dashboard/exportar").header("Authorization", bearer(gr1)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"dashboard-rede.csv\""))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsByteArray();
        String csv = new String(dashboard, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Loja;Total de produtos;OK;Atenção;Crítico;Vencidos;Valor em risco (R$)\r\n");
        assertThat(csv).contains("'=SOMA(A1);1;0;0;0;1;20,00").contains("TOTAL DA REDE;1;0;0;0;1;20,00");
        assertThat(csv).doesNotContain("\r\n=SOMA");

        String perdas = new String(mockMvc.perform(get("/api/v1/redes/minha/relatorios/perdas/exportar").header("Authorization", bearer(gr1)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(perdas).contains("'=SOMA(A1);2;10,00").contains("TOTAL DA REDE;2;10,00").doesNotContain("Lua Norte");
    }

    // ---------- transferências ----------

    @Test
    void transferenciaDeveMoverEstoqueEManterRastroDeAuditoria() throws Exception {
        Produto origem = produtoRepository.save(Produto.builder().nome("Iogurte").categoria("Laticínios")
                .codigoBarras("7890000000011").lote("L7").quantidade(10).precoCusto(new BigDecimal("2.00"))
                .dataValidade(LocalDate.now().plusDays(5)).situacaoValidade(SituacaoValidade.CRITICO).estabelecimento(l1).build());

        String resposta = transferir(gr1, origem.getId(), l2.getId(), 4, 201);
        assertThat((String) JsonPath.read(resposta, "$.dados.origemNome")).isEqualTo("Sol Centro");
        assertThat((String) JsonPath.read(resposta, "$.dados.destinoNome")).isEqualTo("=SOMA(A1)");
        assertThat((String) JsonPath.read(resposta, "$.dados.registradoPor")).isEqualTo("gr1@teste.com");

        assertThat(produtoRepository.findById(origem.getId()).orElseThrow().getQuantidade()).isEqualTo(6);
        var noDestino = produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(l2.getId());
        assertThat(noDestino).hasSize(1);
        Produto recebido = noDestino.get(0);
        assertThat(recebido.getQuantidade()).isEqualTo(4);
        assertThat(recebido.getNome()).isEqualTo("Iogurte");
        assertThat(recebido.getLote()).isEqualTo("L7");
        assertThat(recebido.getDataValidade()).isEqualTo(origem.getDataValidade());
        assertThat(recebido.getPrecoCusto()).isEqualByComparingTo("2.00");
        assertThat(recebido.getSituacaoValidade()).isEqualTo(SituacaoValidade.CRITICO);

        // a saída na origem fica no histórico de baixas, como TRANSFERIDO, e não é perda
        var baixas = movimentacaoBaixaRepository.findAll();
        assertThat(baixas).hasSize(1);
        assertThat(baixas.get(0).getMotivo()).isEqualTo(MotivoBaixa.TRANSFERIDO);
        assertThat(baixas.get(0).getEstabelecimentoId()).isEqualTo(l1.getId());
        mockMvc.perform(get("/api/v1/redes/minha/relatorios/perdas").header("Authorization", bearer(gr1)))
                .andExpect(jsonPath("$.dados.valorTotalPerdido").value(0));
    }

    @Test
    void transferenciasSeguidasDoMesmoLoteDevemSomarNoDestinoEZerarAOrigem() throws Exception {
        Produto origem = produtoRepository.save(Produto.builder().nome("Queijo").codigoBarras("7890000000028").lote("Q1")
                .quantidade(10).dataValidade(LocalDate.now().plusDays(9)).situacaoValidade(SituacaoValidade.ATENCAO)
                .estabelecimento(l1).build());

        transferir(gr1, origem.getId(), l2.getId(), 4, 201);
        transferir(gr1, origem.getId(), l2.getId(), 6, 201);

        var noDestino = produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(l2.getId());
        assertThat(noDestino).hasSize(1);
        assertThat(noDestino.get(0).getQuantidade()).isEqualTo(10);
        Produto origemFinal = produtoRepository.findById(origem.getId()).orElseThrow();
        assertThat(origemFinal.getQuantidade()).isZero();
        assertThat(origemFinal.getAtivo()).isFalse();

        mockMvc.perform(get("/api/v1/redes/minha/transferencias").header("Authorization", bearer(gr1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(2));
        // produto zerado não pode mais ser transferido
        transferir(gr1, origem.getId(), l2.getId(), 1, 404);
    }

    @Test
    void transferenciaNaoDeveSairDaRedeNemUsarProdutoDeFora() throws Exception {
        Produto daL1 = produto(l1, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        Produto daL3 = produto(l3, "Da outra rede", 10, SituacaoValidade.CRITICO, 2, null);

        transferir(gr1, daL1.getId(), l3.getId(), 1, 404);       // destino em outra rede
        transferir(gr1, daL1.getId(), l4.getId(), 1, 404);       // destino sem rede
        transferir(gr1, daL1.getId(), 999999L, 1, 404);          // destino inexistente
        transferir(gr1, daL3.getId(), l1.getId(), 1, 404);       // origem em outra rede
        transferir(gr1, 999999L, l2.getId(), 1, 404);            // produto inexistente

        assertThat(produtoRepository.findById(daL1.getId()).orElseThrow().getQuantidade()).isEqualTo(10);
        assertThat(produtoRepository.findById(daL3.getId()).orElseThrow().getQuantidade()).isEqualTo(10);
        assertThat(produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(l3.getId())).hasSize(1);
        assertThat(movimentacaoBaixaRepository.findAll()).isEmpty();
    }

    @Test
    void transferenciaInvalidaNaoDeveAlterarNada() throws Exception {
        Produto origem = produto(l1, "Leite", 5, SituacaoValidade.CRITICO, 2, null);

        transferir(gr1, origem.getId(), l1.getId(), 1, 422);     // mesma loja
        transferir(gr1, origem.getId(), l2.getId(), 6, 422);     // mais que o estoque
        transferir(gr1, origem.getId(), l2.getId(), 0, 400);     // quantidade inválida

        assertThat(produtoRepository.findById(origem.getId()).orElseThrow().getQuantidade()).isEqualTo(5);
        assertThat(produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(l2.getId())).isEmpty();
        assertThat(movimentacaoBaixaRepository.findAll()).isEmpty();
    }

    @Test
    void produtoSemCodigoDeBarrasGeraSempreUmNovoRegistroNoDestino() throws Exception {
        Produto origem = produto(l1, "Pão", 10, SituacaoValidade.CRITICO, 1, null);

        transferir(gr1, origem.getId(), l2.getId(), 3, 201);
        transferir(gr1, origem.getId(), l2.getId(), 3, 201);

        assertThat(produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(l2.getId())).hasSize(2);
    }

    @Test
    void historicoDeTransferenciasEhDaPropriaRede() throws Exception {
        Produto daL1 = produto(l1, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        transferir(gr1, daL1.getId(), l2.getId(), 2, 201);

        mockMvc.perform(get("/api/v1/redes/minha/transferencias").header("Authorization", bearer(gr1)))
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].produtoNome").value("Leite"));
        mockMvc.perform(get("/api/v1/redes/minha/transferencias").header("Authorization", bearer(gr2)))
                .andExpect(jsonPath("$.dados.content.length()").value(0));
    }
}
