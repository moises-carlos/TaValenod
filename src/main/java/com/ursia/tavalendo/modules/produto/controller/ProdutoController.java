package com.ursia.tavalendo.modules.produto.controller;

import com.ursia.tavalendo.core.base.ControllerGenerico;
import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.produto.dto.FiltroProdutoDTO;
import com.ursia.tavalendo.modules.produto.dto.BaixaProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.DashboardResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ImportacaoProdutosResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.MovimentacaoBaixaResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.RelatorioPerdasResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoCatalogoResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoResponseDTO;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.service.ImportacaoProdutoService;
import com.ursia.tavalendo.modules.produto.service.MovimentacaoBaixaService;
import com.ursia.tavalendo.modules.produto.service.ProdutoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Controller REST responsável pelos endpoints de produtos e controle de validade ({@code /api/v1/produtos}).
 * Expõe cadastro, edição, busca paginada, alertas, baixa e dashboard, isolados por estabelecimento.
 */
@RestController
@RequestMapping("/api/v1/produtos")
public class ProdutoController extends ControllerGenerico<Produto, Long, ProdutoResponseDTO> {

    private final ProdutoService produtoService;
    private final MovimentacaoBaixaService movimentacaoBaixaService;
    private final ImportacaoProdutoService importacaoProdutoService;
    private final Clock clock;

    public ProdutoController(
            ProdutoService produtoService,
            MovimentacaoBaixaService movimentacaoBaixaService,
            ImportacaoProdutoService importacaoProdutoService,
            Clock clock
    ) {
        super(produtoService);
        this.produtoService = produtoService;
        this.movimentacaoBaixaService = movimentacaoBaixaService;
        this.importacaoProdutoService = importacaoProdutoService;
        this.clock = clock;
    }

    @Override
    protected ProdutoResponseDTO paraResponseDTO(Produto entidade) {
        return ProdutoResponseDTO.deEntidade(entidade, this.clock);
    }

    /**
     * Produtos ativos da loja, paginados (padrão: 20 por página, por validade).
     * Antes devolvia o estoque inteiro de uma vez; para filtrar, use {@code /buscar}.
     */
    @GetMapping
    public ResponseEntity<RespostaApi<Page<ProdutoResponseDTO>>> listar(
            @PageableDefault(size = 20, sort = "dataValidade") Pageable pageable
    ) {
        Page<ProdutoResponseDTO> produtos = produtoService.buscar(
                new FiltroProdutoDTO(null, null, null, null, null, null), pageable);
        return ResponseEntity.ok(RespostaApi.sucesso(produtos, "Produtos listados com sucesso."));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RespostaApi<ProdutoResponseDTO>> buscarProduto(@PathVariable Long id) {
        ProdutoResponseDTO produto = produtoService.buscarDaLoja(id);
        return ResponseEntity.ok(RespostaApi.sucesso(produto, "Registro encontrado com sucesso."));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<RespostaApi<Void>> excluirProduto(@PathVariable Long id) {
        produtoService.excluirDaLoja(id);
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Registro removido com sucesso."));
    }

    @PostMapping
    public ResponseEntity<RespostaApi<ProdutoResponseDTO>> cadastrar(
            @Valid @RequestBody ProdutoRequestDTO dto
    ) {
        ProdutoResponseDTO resposta = produtoService.cadastrar(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespostaApi.criado(resposta, "Produto cadastrado com sucesso."));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RespostaApi<ProdutoResponseDTO>> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody ProdutoRequestDTO dto
    ) {
        ProdutoResponseDTO resposta = produtoService.atualizar(id, dto);
        return ResponseEntity.ok(RespostaApi.sucesso(resposta, "Produto atualizado com sucesso."));
    }

    /**
     * Busca paginada. {@code categoria} e {@code situacao} aceitam vários valores
     * ({@code ?situacao=CRITICO&situacao=VENCIDO}); {@code termo} procura em nome, categoria,
     * lote e código de barras.
     */
    @GetMapping("/buscar")
    public ResponseEntity<RespostaApi<Page<ProdutoResponseDTO>>> buscar(
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) String termo,
            @RequestParam(required = false) List<String> categoria,
            @RequestParam(required = false) List<SituacaoValidade> situacao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @PageableDefault(size = 20, sort = "dataValidade") Pageable pageable
    ) {
        Page<ProdutoResponseDTO> resultado = produtoService.buscar(
                new FiltroProdutoDTO(nome, termo, categoria, situacao, inicio, fim), pageable);
        return ResponseEntity.ok(RespostaApi.sucesso(resultado, "Busca realizada com sucesso."));
    }

    @GetMapping("/alertas")
    public ResponseEntity<RespostaApi<List<ProdutoResponseDTO>>> listarAlertas() {
        List<ProdutoResponseDTO> alertas = produtoService.listarAlertas();
        return ResponseEntity.ok(RespostaApi.sucesso(alertas, "Alertas carregados com sucesso."));
    }

    @PostMapping("/{id}/baixa")
    public ResponseEntity<RespostaApi<Void>> darBaixa(
            @PathVariable Long id,
            @Valid @RequestBody BaixaProdutoRequestDTO dto
    ) {
        movimentacaoBaixaService.darBaixa(id, dto);
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Baixa registrada com sucesso."));
    }

    @GetMapping("/historico")
    public ResponseEntity<RespostaApi<Page<MovimentacaoBaixaResponseDTO>>> listarHistorico(
            @RequestParam(required = false) MotivoBaixa motivo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @PageableDefault(size = 20, sort = "dataBaixa", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<MovimentacaoBaixaResponseDTO> resultado =
                movimentacaoBaixaService.buscarHistorico(motivo, inicio, fim, pageable);
        return ResponseEntity.ok(RespostaApi.sucesso(resultado, "Histórico de baixas carregado com sucesso."));
    }

    @GetMapping("/relatorios/perdas")
    public ResponseEntity<RespostaApi<RelatorioPerdasResponseDTO>> relatorioPerdas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim
    ) {
        RelatorioPerdasResponseDTO relatorio = movimentacaoBaixaService.gerarRelatorioPerdas(inicio, fim);
        return ResponseEntity.ok(RespostaApi.sucesso(relatorio, "Relatório de perdas gerado com sucesso."));
    }

    @PostMapping(value = "/importar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RespostaApi<ImportacaoProdutosResponseDTO>> importar(
            @RequestParam("arquivo") MultipartFile arquivo
    ) {
        ImportacaoProdutosResponseDTO resultado = importacaoProdutoService.importar(arquivo);
        String mensagem = resultado.erros().isEmpty()
                ? "Importação concluída."
                : "Nenhum produto foi importado: corrija as linhas com erro e envie o arquivo novamente.";
        return ResponseEntity.ok(RespostaApi.sucesso(resultado, mensagem));
    }

    @GetMapping("/codigo/{codigoBarras}")
    public ResponseEntity<RespostaApi<ProdutoCatalogoResponseDTO>> buscarPorCodigoBarras(
            @PathVariable String codigoBarras
    ) {
        ProdutoCatalogoResponseDTO resposta = produtoService.buscarPorCodigoBarras(codigoBarras);
        return ResponseEntity.ok(RespostaApi.sucesso(resposta, "Produto localizado no catálogo com sucesso."));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<RespostaApi<DashboardResponseDTO>> obterDashboard() {
        DashboardResponseDTO dashboard = produtoService.obterResumoDashboard();
        return ResponseEntity.ok(RespostaApi.sucesso(dashboard, "Dashboard carregado com sucesso."));
    }
}