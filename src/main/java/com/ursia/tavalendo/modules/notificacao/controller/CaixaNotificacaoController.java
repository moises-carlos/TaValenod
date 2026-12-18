package com.ursia.tavalendo.modules.notificacao.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.notificacao.dto.NotificacaoCaixaResponseDTO;
import com.ursia.tavalendo.modules.notificacao.service.CaixaNotificacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Caixa de entrada de notificações do usuário logado. */
@RestController
@RequestMapping("/api/v1/notificacoes")
@RequiredArgsConstructor
public class CaixaNotificacaoController {

    private final CaixaNotificacaoService caixaNotificacaoService;

    @GetMapping
    public ResponseEntity<RespostaApi<Page<NotificacaoCaixaResponseDTO>>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(RespostaApi.sucesso(caixaNotificacaoService.listar(page, size), "Notificações listadas."));
    }

    @GetMapping("/nao-lidas")
    public ResponseEntity<RespostaApi<Map<String, Long>>> naoLidas() {
        return ResponseEntity.ok(RespostaApi.sucesso(
                Map.of("total", caixaNotificacaoService.contarNaoLidas()), "Total de não lidas."));
    }

    @PutMapping("/{id}/lida")
    public ResponseEntity<RespostaApi<Void>> marcarComoLida(@PathVariable Long id) {
        caixaNotificacaoService.marcarComoLida(id);
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Notificação marcada como lida."));
    }

    @PutMapping("/lidas")
    public ResponseEntity<RespostaApi<Map<String, Integer>>> marcarTodasComoLidas() {
        return ResponseEntity.ok(RespostaApi.sucesso(
                Map.of("marcadas", caixaNotificacaoService.marcarTodasComoLidas()), "Notificações marcadas como lidas."));
    }
}
