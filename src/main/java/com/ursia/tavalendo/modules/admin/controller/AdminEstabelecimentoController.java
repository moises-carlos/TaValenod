package com.ursia.tavalendo.modules.admin.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.admin.service.AdminEstabelecimentoService;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoResponseDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Gestão das lojas pelo ADMIN ({@code /api/v1/admin/estabelecimentos}): listar inclusive as
 * desativadas, editar, desativar e reativar. Os dados de dentro da loja ficam em
 * {@link AdminLojaController}.
 */
@RestController
@RequestMapping("/api/v1/admin/estabelecimentos")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminEstabelecimentoController {

    private final AdminEstabelecimentoService adminEstabelecimentoService;

    @GetMapping
    public ResponseEntity<RespostaApi<List<EstabelecimentoResponseDTO>>> listar(
            @RequestParam(defaultValue = "false") boolean incluirInativas) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                adminEstabelecimentoService.listar(incluirInativas), "Lojas listadas."));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RespostaApi<EstabelecimentoResponseDTO>> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminEstabelecimentoService.buscar(id), "Loja encontrada."));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RespostaApi<EstabelecimentoResponseDTO>> atualizar(
            @PathVariable Long id, @Valid @RequestBody EstabelecimentoRequestDTO dto) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminEstabelecimentoService.atualizar(id, dto), "Loja atualizada."));
    }

    @PutMapping("/{id}/desativar")
    public ResponseEntity<RespostaApi<EstabelecimentoResponseDTO>> desativar(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminEstabelecimentoService.desativar(id),
                "Loja desativada. Os usuários dela perderam o acesso."));
    }

    @PutMapping("/{id}/reativar")
    public ResponseEntity<RespostaApi<EstabelecimentoResponseDTO>> reativar(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(adminEstabelecimentoService.reativar(id), "Loja reativada."));
    }
}
