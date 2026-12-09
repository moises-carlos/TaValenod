package com.ursia.tavalendo.modules.admin.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.admin.dto.AdminUsuarioResponseDTO;
import com.ursia.tavalendo.modules.admin.dto.AtualizarUsuarioAdminRequestDTO;
import com.ursia.tavalendo.modules.admin.dto.CriarUsuarioAdminRequestDTO;
import com.ursia.tavalendo.modules.admin.dto.RedefinirSenhaRequestDTO;
import com.ursia.tavalendo.modules.admin.service.AdminUsuarioService;
import com.ursia.tavalendo.modules.admin.service.AdminUsuarioService.Situacao;
import com.ursia.tavalendo.modules.usuario.model.Role;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Gestão de usuários pelo ADMIN ({@code /api/v1/admin/usuarios}). */
@RestController
@RequestMapping("/api/v1/admin/usuarios")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUsuarioController {

    private final AdminUsuarioService adminUsuarioService;

    @GetMapping
    public ResponseEntity<RespostaApi<Page<AdminUsuarioResponseDTO>>> buscar(
            @RequestParam(required = false) String termo,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Long estabelecimentoId,
            @RequestParam(required = false) Long redeId,
            @RequestParam(required = false) Situacao situacao,
            @PageableDefault(size = 30, sort = "nome") Pageable pageable
    ) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                adminUsuarioService.buscar(termo, role, estabelecimentoId, redeId, situacao, pageable),
                "Usuários listados."));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RespostaApi<AdminUsuarioResponseDTO>> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminUsuarioService.buscarPorId(id), "Usuário encontrado."));
    }

    @PostMapping
    public ResponseEntity<RespostaApi<AdminUsuarioResponseDTO>> criar(@Valid @RequestBody CriarUsuarioAdminRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespostaApi.criado(adminUsuarioService.criar(dto), "Usuário criado."));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RespostaApi<AdminUsuarioResponseDTO>> atualizar(
            @PathVariable Long id, @Valid @RequestBody AtualizarUsuarioAdminRequestDTO dto) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminUsuarioService.atualizar(id, dto), "Usuário atualizado."));
    }

    @PutMapping("/{id}/senha")
    public ResponseEntity<RespostaApi<Void>> redefinirSenha(
            @PathVariable Long id, @Valid @RequestBody RedefinirSenhaRequestDTO dto) {
        adminUsuarioService.redefinirSenha(id, dto.senha());
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Senha redefinida. As sessões abertas foram encerradas."));
    }

    @PutMapping("/{id}/desativar")
    public ResponseEntity<RespostaApi<AdminUsuarioResponseDTO>> desativar(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminUsuarioService.desativar(id), "Usuário desativado."));
    }

    @PutMapping("/{id}/reativar")
    public ResponseEntity<RespostaApi<AdminUsuarioResponseDTO>> reativar(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminUsuarioService.reativar(id), "Usuário reativado."));
    }
}
