package com.ursia.tavalendo;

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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da Fase 3: baixa parcial, histórico, relatório de perdas em R$, valor em risco,
 * auditoria e importação por CSV.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Transactional
class BaixaRelatorioImportacaoWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private ProvedorTokenJwt provedorTokenJwt;

    private Estabelecimento lojaA;
    private Estabelecimento lojaB;
    private Usuario operadorA;
    private Usuario operadorB;

    @BeforeEach
    void preparar() {
        lojaA = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja A").cnpj("80000000000001").build());
        lojaB = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja B").cnpj("80000000000002").build());
        operadorA = criarUsuario("op.a.fase3@teste.com", lojaA);
        operadorB = criarUsuario("op.b.fase3@teste.com", lojaB);
    }

    private Usuario criarUsuario(String email, Estabelecimento loja) {
        return usuarioRepository.save(Usuario.builder()
                .nome(email).email(email).senha("hash").role(Role.OPERADOR).estabelecimento(loja).build());
    }

    private String bearer(Usuario u) {
        return "Bearer " + provedorTokenJwt.gerarAccessToken(u.getEmail(), u.getRole().name());
    }

    private Produto produto(Estabelecimento loja, String nome, int quantidade, String custo,
                            SituacaoValidade situacao, String categoria) {
        return produtoRepository.save(Produto.builder()
                .nome(nome)
                .categoria(categoria)
                .quantidade(quantidade)
                .precoCusto(custo != null ? new BigDecimal(custo) : null)
                .dataValidade(LocalDate.now().plusDays(3))
                .situacaoValidade(situacao)
                .estabelecimento(loja)
                .build());
    }

    private void baixa(Usuario u, Long produtoId, String motivo, Integer quantidade, int statusEsperado) throws Exception {
        String corpo = quantidade == null
                ? "{\"motivo\":\"" + motivo + "\"}"
                : "{\"motivo\":\"" + motivo + "\",\"quantidade\":" + quantidade + "}";
        mockMvc.perform(post("/api/v1/produtos/{id}/baixa", produtoId)
                        .header("Authorization", bearer(u))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().is(statusEsperado));
    }

    @Test
    void baixaParcialDeveManterProdutoAtivoComEstoqueRestante() throws Exception {
        Produto p = produto(lojaA, "Leite", 10, "2.50", SituacaoValidade.CRITICO, "Laticínios");

        baixa(operadorA, p.getId(), "DESCARTADO", 4, 200);

        Produto atualizado = produtoRepository.findById(p.getId()).orElseThrow();
        assertThat(atualizado.getAtivo()).isTrue();
        assertThat(atualizado.getQuantidade()).isEqualTo(6);
    }

    @Test
    void baixaTotalDeveDesativarProdutoEBaixaOmitidaBaixaTodoOEstoque() throws Exception {
        Produto p = produto(lojaA, "Iogurte", 5, "1.00", SituacaoValidade.CRITICO, "Laticínios");

        baixa(operadorA, p.getId(), "VENDIDO", null, 200);

        Produto atualizado = produtoRepository.findById(p.getId()).orElseThrow();
        assertThat(atualizado.getAtivo()).isFalse();
        assertThat(atualizado.getQuantidade()).isZero();
        // produto desativado não aceita nova baixa
        baixa(operadorA, p.getId(), "VENDIDO", 1, 404);
    }

    @Test
    void baixaMaiorQueOEstoqueDeveSerRejeitada() throws Exception {
        Produto p = produto(lojaA, "Queijo", 3, "5.00", SituacaoValidade.CRITICO, "Laticínios");

        baixa(operadorA, p.getId(), "DESCARTADO", 4, 422);

        assertThat(produtoRepository.findById(p.getId()).orElseThrow().getQuantidade()).isEqualTo(3);
    }

    @Test
    void naoDeveDarBaixaEmProdutoDeOutraLoja() throws Exception {
        Produto p = produto(lojaA, "Manteiga", 3, "5.00", SituacaoValidade.CRITICO, "Laticínios");

        baixa(operadorB, p.getId(), "DESCARTADO", 1, 404);
    }

    @Test
    void historicoDeveListarBaixasApenasDaPropriaLoja() throws Exception {
        Produto p = produto(lojaA, "Presunto", 10, "3.00", SituacaoValidade.CRITICO, "Frios");
        baixa(operadorA, p.getId(), "DESCARTADO", 2, 200);

        mockMvc.perform(get("/api/v1/produtos/historico").header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(1))
                .andExpect(jsonPath("$.dados.content[0].produtoNome").value("Presunto"))
                .andExpect(jsonPath("$.dados.content[0].quantidade").value(2))
                .andExpect(jsonPath("$.dados.content[0].valorCusto").value(6.0))
                .andExpect(jsonPath("$.dados.content[0].registradoPor").value(operadorA.getEmail()));

        mockMvc.perform(get("/api/v1/produtos/historico").header("Authorization", bearer(operadorB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.content.length()").value(0));
    }

    @Test
    void relatorioDePerdasDeveSomarApenasDescartadosAPrecoDeCusto() throws Exception {
        Produto leite = produto(lojaA, "Leite", 10, "2.50", SituacaoValidade.CRITICO, "Laticínios");
        Produto pao = produto(lojaA, "Pão", 10, null, SituacaoValidade.CRITICO, "Padaria");
        baixa(operadorA, leite.getId(), "DESCARTADO", 4, 200);   // 4 x 2,50 = 10,00
        baixa(operadorA, leite.getId(), "VENDIDO", 3, 200);      // não é perda
        baixa(operadorA, pao.getId(), "DESCARTADO", 2, 200);     // sem custo: não valoriza

        mockMvc.perform(get("/api/v1/produtos/relatorios/perdas").header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.valorTotalPerdido").value(10.0))
                .andExpect(jsonPath("$.dados.unidadesDescartadasSemCusto").value(2))
                .andExpect(jsonPath("$.dados.porMotivo.length()").value(2))
                .andExpect(jsonPath("$.dados.perdasPorCategoria[0].categoria").value("Laticínios"))
                .andExpect(jsonPath("$.dados.perdasPorCategoria[0].valor").value(10.0));
    }

    @Test
    void relatorioDePerdasNaoDeveMisturarLojas() throws Exception {
        Produto p = produto(lojaA, "Leite", 10, "2.50", SituacaoValidade.CRITICO, "Laticínios");
        baixa(operadorA, p.getId(), "DESCARTADO", 4, 200);

        mockMvc.perform(get("/api/v1/produtos/relatorios/perdas").header("Authorization", bearer(operadorB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.valorTotalPerdido").value(0))
                .andExpect(jsonPath("$.dados.porMotivo.length()").value(0));
    }

    @Test
    void relatorioComPeriodoInvertidoDeveSerRejeitado() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/relatorios/perdas")
                        .param("inicio", "2026-12-10").param("fim", "2026-12-01")
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void dashboardDeveInformarValorEmRiscoSemContarProdutosOk() throws Exception {
        produto(lojaA, "Crítico", 10, "2.50", SituacaoValidade.CRITICO, "X");  // 25,00
        produto(lojaA, "Vencido", 2, "5.00", SituacaoValidade.VENCIDO, "X");   // 10,00
        produto(lojaA, "Ok", 100, "9.00", SituacaoValidade.OK, "X");           // fora do risco
        produto(lojaA, "Atenção sem custo", 4, null, SituacaoValidade.ATENCAO, "X"); // conta, sem valor
        Produto inativo = produto(lojaA, "Baixado", 7, "1.00", SituacaoValidade.CRITICO, "X");
        inativo.setAtivo(false);
        produtoRepository.save(inativo);
        produto(lojaB, "Outra loja", 50, "3.00", SituacaoValidade.VENCIDO, "X");

        mockMvc.perform(get("/api/v1/produtos/dashboard").header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.totalProdutos").value(4))
                .andExpect(jsonPath("$.dados.ok").value(1))
                .andExpect(jsonPath("$.dados.atencao").value(1))
                .andExpect(jsonPath("$.dados.critico").value(1))
                .andExpect(jsonPath("$.dados.vencidos").value(1))
                .andExpect(jsonPath("$.dados.valorEmRisco").value(35.0));
    }

    @Test
    void dashboardDeLojaSemProdutosDeveVirZerado() throws Exception {
        mockMvc.perform(get("/api/v1/produtos/dashboard").header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.totalProdutos").value(0))
                .andExpect(jsonPath("$.dados.vencidos").value(0))
                .andExpect(jsonPath("$.dados.valorEmRisco").value(0));
    }

    @Test
    void cadastroDeveRegistrarPrecosEAuditoriaDoUsuario() throws Exception {
        String corpo = "{\"nome\":\"Suco\",\"quantidade\":3,\"dataValidade\":\"" + LocalDate.now().plusDays(20)
                + "\",\"precoCusto\":4.10,\"precoVenda\":6.90}";

        mockMvc.perform(post("/api/v1/produtos")
                        .header("Authorization", bearer(operadorA))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.precoCusto").value(4.1))
                .andExpect(jsonPath("$.dados.precoVenda").value(6.9))
                .andExpect(jsonPath("$.dados.criadoPor").value(operadorA.getEmail()));
    }

    @Test
    void precoNegativoDeveSerRejeitado() throws Exception {
        String corpo = "{\"nome\":\"Suco\",\"quantidade\":3,\"dataValidade\":\"" + LocalDate.now().plusDays(20)
                + "\",\"precoCusto\":-1}";

        mockMvc.perform(post("/api/v1/produtos")
                        .header("Authorization", bearer(operadorA))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest());
    }

    @Test
    void importacaoCsvValidaDeveGravarTodasAsLinhas() throws Exception {
        String csv = "Nome;Categoria;Código de Barras;Quantidade;Validade;Custo;Venda\n"
                + "Arroz 5kg;Grãos;7891000100103;10;25/12/2030;\"22,50\";29,90\n"
                + "Feijão;Grãos;7891000100110;5;2030-11-01;8.40;\n";
        MockMultipartFile arquivo = new MockMultipartFile(
                "arquivo", "produtos.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/produtos/importar").file(arquivo)
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Importação concluída."))
                .andExpect(jsonPath("$.dados.totalLinhas").value(2))
                .andExpect(jsonPath("$.dados.importados").value(2))
                .andExpect(jsonPath("$.dados.erros.length()").value(0));

        var produtos = produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(lojaA.getId());
        assertThat(produtos).extracting(Produto::getNome).containsExactlyInAnyOrder("Arroz 5kg", "Feijão");
        assertThat(produtos).filteredOn(p -> p.getNome().equals("Arroz 5kg"))
                .first().extracting(Produto::getPrecoCusto).isEqualTo(new BigDecimal("22.50"));
        assertThat(produtos).allSatisfy(p -> assertThat(p.getSituacaoValidade()).isEqualTo(SituacaoValidade.OK));
        // isolamento: a loja B continua sem produtos
        assertThat(produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(lojaB.getId())).isEmpty();
    }

    @Test
    void importacaoComLinhaInvalidaNaoGravaNenhumProdutoEListaOsErros() throws Exception {
        String csv = "Nome;Categoria;Código de Barras;Quantidade;Validade;Custo;Venda\n"
                + "Arroz 5kg;Grãos;7891000100103;10;25/12/2030;\"22,50\";29,90\n"
                + "Feijão;Grãos;7891000100110;5;2030-11-01;8.40;\n"
                + "Sem quantidade;Grãos;;0;2030-11-01;;\n"
                + "Data ruim;Grãos;;1;31-13-2030;;\n";
        MockMultipartFile arquivo = new MockMultipartFile(
                "arquivo", "produtos.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/produtos/importar").file(arquivo)
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value(
                        "Nenhum produto foi importado: corrija as linhas com erro e envie o arquivo novamente."))
                .andExpect(jsonPath("$.dados.totalLinhas").value(4))
                .andExpect(jsonPath("$.dados.importados").value(0))
                .andExpect(jsonPath("$.dados.erros.length()").value(2))
                .andExpect(jsonPath("$.dados.erros[0].linha").value(4))
                .andExpect(jsonPath("$.dados.erros[1].linha").value(5));

        assertThat(produtoRepository.findByEstabelecimentoIdAndAtivoTrueOrderByDataValidadeAsc(lojaA.getId())).isEmpty();
    }

    @Test
    void importacaoSemColunaObrigatoriaDeveSerRejeitada() throws Exception {
        MockMultipartFile arquivo = new MockMultipartFile(
                "arquivo", "produtos.csv", "text/csv", "nome;categoria\nArroz;Grãos\n".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/produtos/importar").file(arquivo)
                        .header("Authorization", bearer(operadorA)))
                .andExpect(status().isUnprocessableEntity());
    }
}
