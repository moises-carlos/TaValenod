package com.ursia.tavalendo.modules.admin.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.admin.service.AdminLojaService;
import com.ursia.tavalendo.modules.admin.service.AdminProdutoService;
import com.ursia.tavalendo.modules.produto.dto.BaixaProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.DashboardResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoRequestDTO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.ursia.tavalendo.modules.produto.dto.FiltroProdutoDTO;
import com.ursia.tavalendo.modules.produto.dto.MovimentacaoBaixaResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.RelatorioPerdasResponseDTO;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.service.MovimentacaoBaixaService;
import com.ursia.tavalendo.modules.produto.service.ProdutoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Visão do ADMIN sobre uma loja ({@code /api/v1/admin/estabelecimentos/{id}/...}): os mesmos
 * dados que a loja vê no app e, quando preciso, edição, baixa e exclusão de produtos (registradas
 * no log). A loja vem da URL e é validada (existe e está ativa) antes de cada operação.
 */
@RestController
@RequestMapping("/api/v1/admin/estabelecimentos/{estabelecimentoId}")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminLojaController {

    private final AdminLojaService adminLojaService;
    private final AdminProdutoService adminProdutoService;
    private final ProdutoService produtoService;
    private final MovimentacaoBaixaService movimentacaoBaixaService;

    @GetMapping("/dashboard")
    public ResponseEntity<RespostaApi<DashboardResponseDTO>> dashboard(@PathVariable Long estabelecimentoId) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        return ResponseEntity.ok(RespostaApi.sucesso(
                produtoService.obterResumoDashboard(lojaId), "Dashboard carregado com sucesso."));
    }

    /** Mesmos filtros de {@code GET /api/v1/produtos/buscar}. */
    @GetMapping("/produtos")
    public ResponseEntity<RespostaApi<Page<ProdutoResponseDTO>>> produtos(
            @PathVariable Long estabelecimentoId,
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) String termo,
            @RequestParam(required = false) List<String> categoria,
            @RequestParam(required = false) List<SituacaoValidade> situacao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @PageableDefault(size = 20, sort = "dataValidade") Pageable pageable
    ) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        Page<ProdutoResponseDTO> resultado = produtoService.buscar(
                lojaId, new FiltroProdutoDTO(nome, termo, categoria, situacao, inicio, fim), pageable);
        return ResponseEntity.ok(RespostaApi.sucesso(resultado, "Busca realizada com sucesso."));
    }

    @GetMapping("/produtos/{produtoId}")
    public ResponseEntity<RespostaApi<ProdutoResponseDTO>> produto(
            @PathVariable Long estabelecimentoId, @PathVariable Long produtoId) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        return ResponseEntity.ok(RespostaApi.sucesso(
                produtoService.buscarNaLoja(lojaId, produtoId), "Registro encontrado com sucesso."));
    }

    /** Edição pelo ADMIN (opcional: cuidar do produto é da loja). Fica no log de ações. */
    @PutMapping("/produtos/{produtoId}")
    public ResponseEntity<RespostaApi<ProdutoResponseDTO>> editarProduto(
            @PathVariable Long estabelecimentoId, @PathVariable Long produtoId,
            @Valid @RequestBody ProdutoRequestDTO dto) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                adminProdutoService.editar(estabelecimentoId, produtoId, dto), "Produto atualizado."));
    }

    @PostMapping("/produtos/{produtoId}/baixa")
    public ResponseEntity<RespostaApi<Void>> darBaixa(
            @PathVariable Long estabelecimentoId, @PathVariable Long produtoId,
            @Valid @RequestBody BaixaProdutoRequestDTO dto) {
        adminProdutoService.darBaixa(estabelecimentoId, produtoId, dto);
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Baixa registrada."));
    }

    @DeleteMapping("/produtos/{produtoId}")
    public ResponseEntity<RespostaApi<Void>> excluirProduto(
            @PathVariable Long estabelecimentoId, @PathVariable Long produtoId) {
        adminProdutoService.excluir(estabelecimentoId, produtoId);
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Produto excluído."));
    }

    @GetMapping("/alertas")
    public ResponseEntity<RespostaApi<List<ProdutoResponseDTO>>> alertas(@PathVariable Long estabelecimentoId) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        return ResponseEntity.ok(RespostaApi.sucesso(
                produtoService.listarAlertas(lojaId), "Alertas carregados com sucesso."));
    }

    @GetMapping("/historico")
    public ResponseEntity<RespostaApi<Page<MovimentacaoBaixaResponseDTO>>> historico(
            @PathVariable Long estabelecimentoId,
            @RequestParam(required = false) MotivoBaixa motivo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @PageableDefault(size = 20, sort = "dataBaixa", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        return ResponseEntity.ok(RespostaApi.sucesso(
                movimentacaoBaixaService.buscarHistorico(lojaId, motivo, inicio, fim, pageable),
                "Histórico de baixas carregado com sucesso."));
    }

    @GetMapping("/relatorios/perdas")
    public ResponseEntity<RespostaApi<RelatorioPerdasResponseDTO>> perdas(
            @PathVariable Long estabelecimentoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim
    ) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        return ResponseEntity.ok(RespostaApi.sucesso(
                movimentacaoBaixaService.gerarRelatorioPerdas(lojaId, inicio, fim),
                "Relatório de perdas gerado com sucesso."));
    }
}
