package com.ursia.tavalendo.modules.admin.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.admin.dto.AdminPainelResponseDTO;
import com.ursia.tavalendo.modules.admin.service.AdminPainelService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Painel geral do ADMIN ({@code /api/v1/admin/painel}): todas as lojas em uma resposta. */
@RestController
@RequestMapping("/api/v1/admin/painel")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPainelController {

    private final AdminPainelService adminPainelService;

    /** {@code inicio}/{@code fim} definem o período das perdas (padrão: últimos 30 dias). */
    @GetMapping
    public ResponseEntity<RespostaApi<AdminPainelResponseDTO>> painel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim
    ) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminPainelService.montar(inicio, fim), "Painel carregado."));
    }
}
