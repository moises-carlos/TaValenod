package com.ursia.tavalendo.modules.admin.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.notificacao.dto.EnviarNotificacaoRequestDTO;
import com.ursia.tavalendo.modules.notificacao.dto.EnvioNotificacaoResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.NotificacaoAdminResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.PreviaEnvioResponseDTO;
import com.ursia.tavalendo.modules.notificacao.model.CategoriaNotificacao;
import com.ursia.tavalendo.modules.notificacao.service.DisparoNotificacaoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Notificações do ADMIN para as lojas ({@code /api/v1/admin/notificacoes}): prévia, envio e
 * histórico. Quem da loja recebe é decidido pela categoria, não por quem envia.
 */
@RestController
@RequestMapping("/api/v1/admin/notificacoes")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminNotificacaoController {

    private final DisparoNotificacaoService disparoNotificacaoService;

    @PostMapping("/previa")
    public ResponseEntity<RespostaApi<PreviaEnvioResponseDTO>> previa(@Valid @RequestBody EnviarNotificacaoRequestDTO dto) {
        return ResponseEntity.ok(RespostaApi.sucesso(disparoNotificacaoService.previa(dto), "Prévia montada."));
    }

    @PostMapping
    public ResponseEntity<RespostaApi<EnvioNotificacaoResponseDTO>> enviar(@Valid @RequestBody EnviarNotificacaoRequestDTO dto) {
        EnvioNotificacaoResponseDTO resultado = disparoNotificacaoService.enviar(dto);
        int enviadas = resultado.enviadas().size();
        String mensagem = enviadas == 0 ? "Nenhuma loja recebeu a notificação."
                : enviadas == 1 ? "Notificação enviada para 1 loja." : "Notificação enviada para " + enviadas + " lojas.";
        return ResponseEntity.status(HttpStatus.CREATED).body(RespostaApi.criado(resultado, mensagem));
    }

    @GetMapping
    public ResponseEntity<RespostaApi<Page<NotificacaoAdminResponseDTO>>> listar(
            @RequestParam(required = false) Long estabelecimentoId,
            @RequestParam(required = false) CategoriaNotificacao categoria,
            @PageableDefault(size = 20, sort = "criadoEm", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                disparoNotificacaoService.buscar(estabelecimentoId, categoria, pageable), "Notificações listadas."));
    }
}
