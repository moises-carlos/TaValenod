package com.ursia.tavalendo.modules.admin.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.admin.dto.AlertaAdminDTO;
import com.ursia.tavalendo.modules.admin.service.AdminAlertaService;
import com.ursia.tavalendo.modules.admin.service.AdminExportacaoService;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Alertas do ADMIN e exportações em CSV ({@code /api/v1/admin}). */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminRelatorioController {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final AdminAlertaService adminAlertaService;
    private final AdminExportacaoService adminExportacaoService;

    @GetMapping("/alertas")
    public ResponseEntity<RespostaApi<List<AlertaAdminDTO>>> alertas() {
        return ResponseEntity.ok(RespostaApi.sucesso(adminAlertaService.listar(), "Alertas carregados."));
    }

    /** Lojas com os números do painel; {@code inicio}/{@code fim} definem o período das perdas. */
    @GetMapping("/exportar/lojas")
    public ResponseEntity<byte[]> exportarLojas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return csv("lojas.csv", adminExportacaoService.lojas(inicio, fim));
    }

    @GetMapping("/estabelecimentos/{estabelecimentoId}/produtos/exportar")
    public ResponseEntity<byte[]> exportarProdutos(
            @PathVariable Long estabelecimentoId,
            @RequestParam(required = false) List<SituacaoValidade> situacao) {
        return csv("produtos-loja-" + estabelecimentoId + ".csv",
                adminExportacaoService.produtos(estabelecimentoId, situacao));
    }

    @GetMapping("/estabelecimentos/{estabelecimentoId}/relatorios/perdas/exportar")
    public ResponseEntity<byte[]> exportarBaixas(
            @PathVariable Long estabelecimentoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return csv("baixas-loja-" + estabelecimentoId + ".csv",
                adminExportacaoService.baixas(estabelecimentoId, inicio, fim));
    }

    private ResponseEntity<byte[]> csv(String nomeArquivo, byte[] conteudo) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nomeArquivo + "\"")
                .contentType(CSV)
                .body(conteudo);
    }
}
