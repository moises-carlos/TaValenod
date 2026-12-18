package com.ursia.tavalendo.modules.admin.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.admin.dto.AcaoAdminResponseDTO;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.service.AcaoAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Log de ações do ADMIN ({@code /api/v1/admin/acoes}). Todas as rotas em {@code /api/v1/admin/**}
 * exigem o papel ADMIN na própria classe, para nenhuma rota nova ficar sem a checagem.
 */
@RestController
@RequestMapping("/api/v1/admin/acoes")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminAcaoController {

    private final AcaoAdminService acaoAdminService;

    @GetMapping
    public ResponseEntity<RespostaApi<Page<AcaoAdminResponseDTO>>> listar(
            @RequestParam(required = false) Long estabelecimentoId,
            @RequestParam(required = false) TipoAcaoAdmin acao,
            @RequestParam(required = false) AlvoAcaoAdmin alvoTipo,
            @PageableDefault(size = 30, sort = "criadoEm", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                acaoAdminService.buscar(estabelecimentoId, acao, alvoTipo, pageable), "Ações do administrador listadas."));
    }
}
