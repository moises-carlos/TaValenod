package com.ursia.tavalendo.modules.usuario.controller;

import com.ursia.tavalendo.core.base.ControllerGenerico;
import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.usuario.dto.AtualizarAssinaturaRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoResponseDTO;
import com.ursia.tavalendo.modules.usuario.dto.UsuarioResponseDTO;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
import com.ursia.tavalendo.modules.usuario.service.EstabelecimentoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller REST responsável pelos endpoints de gerenciamento de estabelecimentos ({@code /api/v1/estabelecimentos}).
 */
@RestController
@RequestMapping("/api/v1/estabelecimentos")
public class EstabelecimentoController extends ControllerGenerico<Estabelecimento, Long, EstabelecimentoResponseDTO> {

    private final EstabelecimentoService estabelecimentoService;

    public EstabelecimentoController(EstabelecimentoService estabelecimentoService) {
        super(estabelecimentoService);
        this.estabelecimentoService = estabelecimentoService;
    }

    @Override
    protected EstabelecimentoResponseDTO paraResponseDTO(Estabelecimento entidade) {
        return EstabelecimentoResponseDTO.deEntidade(entidade);
    }

    @Override
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<List<EstabelecimentoResponseDTO>>> listarTodos() {
        return super.listarTodos();
    }

    @GetMapping("/{id}")
    public ResponseEntity<RespostaApi<EstabelecimentoResponseDTO>> buscarEstabelecimento(@PathVariable Long id) {
        EstabelecimentoResponseDTO resposta = EstabelecimentoResponseDTO.deEntidade(
                estabelecimentoService.buscarVisivelParaUsuarioLogado(id));
        return ResponseEntity.ok(RespostaApi.sucesso(resposta, "Registro encontrado com sucesso."));
    }

    @Override
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<Void>> deletar(@PathVariable Long id) {
        return super.deletar(id);
    }

    @PutMapping("/{id}/assinatura")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<EstabelecimentoResponseDTO>> atualizarAssinatura(
            @PathVariable Long id, @Valid @RequestBody AtualizarAssinaturaRequestDTO dto) {
        EstabelecimentoResponseDTO resposta = estabelecimentoService.atualizarAssinatura(id, dto);
        String mensagem = dto.situacao() == SituacaoAssinatura.SUSPENSA
                ? "Acesso da loja suspenso." : "Acesso da loja liberado.";
        return ResponseEntity.ok(RespostaApi.sucesso(resposta, mensagem));
    }

    @GetMapping("/{id}/usuarios")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<List<UsuarioResponseDTO>>> listarUsuarios(@PathVariable Long id) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                estabelecimentoService.listarUsuarios(id), "Usuários da loja listados com sucesso."));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RespostaApi<EstabelecimentoResponseDTO>> cadastrar(@Valid @RequestBody EstabelecimentoRequestDTO dto) {
        EstabelecimentoResponseDTO resposta = estabelecimentoService.cadastrar(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespostaApi.criado(resposta, "Estabelecimento cadastrado com sucesso."));
    }
}