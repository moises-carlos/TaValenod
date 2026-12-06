package com.ursia.tavalendo.modules.notificacao.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.notificacao.dto.AtualizarPreferenciaRequestDTO;
import com.ursia.tavalendo.modules.notificacao.dto.PreferenciaNotificacaoResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.RegistrarDispositivoRequestDTO;
import com.ursia.tavalendo.modules.notificacao.dto.RemoverDispositivoRequestDTO;
import com.ursia.tavalendo.modules.notificacao.dto.TesteNotificacaoResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.VinculoTelegramResponseDTO;
import com.ursia.tavalendo.modules.notificacao.service.NotificacaoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de alertas ativos: registro de dispositivos para push (Expo), preferências,
 * vínculo com o Telegram e envio de mensagem de teste. Todos atuam sobre o usuário autenticado.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class NotificacaoController {

    private final NotificacaoService notificacaoService;

    @PostMapping("/dispositivos")
    public ResponseEntity<RespostaApi<Void>> registrarDispositivo(
            @Valid @RequestBody RegistrarDispositivoRequestDTO dto
    ) {
        notificacaoService.registrarDispositivo(dto);
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Dispositivo registrado com sucesso."));
    }

    @DeleteMapping("/dispositivos")
    public ResponseEntity<RespostaApi<Void>> removerDispositivo(
            @Valid @RequestBody RemoverDispositivoRequestDTO dto
    ) {
        notificacaoService.removerDispositivo(dto.tokenExpo());
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Dispositivo removido com sucesso."));
    }

    @GetMapping("/notificacoes/preferencias")
    public ResponseEntity<RespostaApi<PreferenciaNotificacaoResponseDTO>> obterPreferencias() {
        return ResponseEntity.ok(RespostaApi.sucesso(notificacaoService.obterPreferencias(), "Preferências carregadas."));
    }

    @PutMapping("/notificacoes/preferencias")
    public ResponseEntity<RespostaApi<PreferenciaNotificacaoResponseDTO>> atualizarPreferencias(
            @Valid @RequestBody AtualizarPreferenciaRequestDTO dto
    ) {
        return ResponseEntity.ok(RespostaApi.sucesso(
                notificacaoService.atualizarPreferencias(dto), "Preferências atualizadas."));
    }

    @PostMapping("/notificacoes/telegram/vinculo")
    public ResponseEntity<RespostaApi<VinculoTelegramResponseDTO>> gerarVinculoTelegram() {
        return ResponseEntity.ok(RespostaApi.sucesso(notificacaoService.gerarCodigoVinculo(), "Código gerado."));
    }

    @DeleteMapping("/notificacoes/telegram/vinculo")
    public ResponseEntity<RespostaApi<Void>> desvincularTelegram() {
        notificacaoService.desvincularTelegram();
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Telegram desvinculado."));
    }

    @PostMapping("/notificacoes/teste")
    public ResponseEntity<RespostaApi<TesteNotificacaoResponseDTO>> enviarTeste() {
        return ResponseEntity.ok(RespostaApi.sucesso(notificacaoService.enviarTeste(), "Teste executado."));
    }
}
