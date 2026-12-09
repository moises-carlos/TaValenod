package com.ursia.tavalendo.modules.rede.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.rede.dto.AlertaRedeResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.DashboardRedeResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.RedeRequestDTO;
import com.ursia.tavalendo.modules.rede.dto.RedeResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.RelatorioPerdasRedeResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.TransferenciaResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.TransferirProdutoRequestDTO;
import com.ursia.tavalendo.modules.rede.service.RedeConsolidadoService;
import com.ursia.tavalendo.modules.rede.service.RedeService;
import com.ursia.tavalendo.modules.rede.service.TransferenciaProdutoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Redes de lojas ({@code /api/v1/redes}). O ADMIN administra redes e vínculos de lojas; o
 * GERENTE_REDE consulta a própria rede ({@code /minha}), vê dashboards e relatórios consolidados,
 * exporta CSV e transfere produtos entre as lojas. O escopo do GERENTE_REDE vem sempre do usuário
 * logado, nunca de parâmetros da requisição.
 */
@RestController
@RequestMapping("/api/v1/redes")
@RequiredArgsConstructor
public class RedeController {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final RedeService redeService;
    private final RedeConsolidadoService consolidadoService;
    private final TransferenciaProdutoService transferenciaService;

    // ---- Administração (ADMIN) ----

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<RedeResponseDTO>> criar(@Valid @RequestBody RedeRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespostaApi.criado(redeService.criar(dto), "Rede criada com sucesso."));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<List<RedeResponseDTO>>> listar() {
        return ResponseEntity.ok(RespostaApi.sucesso(redeService.listar(), "Redes listadas com sucesso."));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<RedeResponseDTO>> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(redeService.buscar(id), "Rede encontrada com sucesso."));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<RedeResponseDTO>> renomear(
            @PathVariable Long id, @Valid @RequestBody RedeRequestDTO dto) {
        return ResponseEntity.ok(RespostaApi.sucesso(redeService.renomear(id, dto), "Rede atualizada."));
    }

    @PostMapping("/{id}/estabelecimentos/{estabelecimentoId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<RedeResponseDTO>> vincular(
            @PathVariable Long id, @PathVariable Long estabelecimentoId) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                redeService.vincularEstabelecimento(id, estabelecimentoId), "Estabelecimento vinculado à rede."));
    }

    @DeleteMapping("/{id}/estabelecimentos/{estabelecimentoId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<RedeResponseDTO>> desvincular(
            @PathVariable Long id, @PathVariable Long estabelecimentoId) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                redeService.desvincularEstabelecimento(id, estabelecimentoId), "Estabelecimento desvinculado da rede."));
    }

    // ---- Visão do GERENTE_REDE ----

    @GetMapping("/minha")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<RespostaApi<RedeResponseDTO>> minhaRede() {
        return ResponseEntity.ok(RespostaApi.sucesso(redeService.minhaRede(), "Rede carregada com sucesso."));
    }

    @GetMapping("/minha/dashboard")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<RespostaApi<DashboardRedeResponseDTO>> dashboard() {
        return ResponseEntity.ok(RespostaApi.sucesso(consolidadoService.dashboard(), "Dashboard da rede carregado com sucesso."));
    }

    @GetMapping("/minha/dashboard/exportar")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<byte[]> exportarDashboard() {
        return csv("dashboard-rede.csv", consolidadoService.exportarDashboardCsv());
    }

    @GetMapping("/minha/alertas")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<RespostaApi<Page<AlertaRedeResponseDTO>>> alertas(
            @PageableDefault(size = 50, sort = "dataValidade") Pageable pageable) {
        return ResponseEntity.ok(RespostaApi.sucesso(consolidadoService.alertas(pageable), "Alertas da rede carregados com sucesso."));
    }

    @GetMapping("/minha/relatorios/perdas")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<RespostaApi<RelatorioPerdasRedeResponseDTO>> perdas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return ResponseEntity.ok(RespostaApi.sucesso(consolidadoService.perdas(inicio, fim), "Relatório de perdas da rede gerado com sucesso."));
    }

    @GetMapping("/minha/relatorios/perdas/exportar")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<byte[]> exportarPerdas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return csv("perdas-rede.csv", consolidadoService.exportarPerdasCsv(inicio, fim));
    }

    @PostMapping("/minha/transferencias")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<RespostaApi<TransferenciaResponseDTO>> transferir(
            @Valid @RequestBody TransferirProdutoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespostaApi.criado(transferenciaService.transferir(dto), "Transferência registrada com sucesso."));
    }

    @GetMapping("/minha/transferencias")
    @PreAuthorize("hasRole('GERENTE_REDE')")
    public ResponseEntity<RespostaApi<Page<TransferenciaResponseDTO>>> transferencias(
            @PageableDefault(size = 20, sort = "dataTransferencia", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(RespostaApi.sucesso(transferenciaService.listar(pageable), "Transferências carregadas com sucesso."));
    }

    private ResponseEntity<byte[]> csv(String nomeArquivo, byte[] conteudo) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nomeArquivo + "\"")
                .contentType(CSV)
                .body(conteudo);
    }
}
