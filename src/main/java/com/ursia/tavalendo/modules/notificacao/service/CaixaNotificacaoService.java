package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.modules.notificacao.dto.NotificacaoCaixaResponseDTO;
import com.ursia.tavalendo.modules.notificacao.model.NotificacaoDestinatario;
import com.ursia.tavalendo.modules.notificacao.repository.NotificacaoDestinatarioRepository;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/** Caixa de entrada do usuário logado: só as notificações em que ele é destinatário. */
@Service
@RequiredArgsConstructor
public class CaixaNotificacaoService {

    private static final int TAMANHO_MAX_PAGINA = 50;

    private final NotificacaoDestinatarioRepository destinatarioRepository;
    private final UsuarioAutenticado usuarioAutenticado;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<NotificacaoCaixaResponseDTO> listar(int pagina, int tamanho) {
        PageRequest pageable = PageRequest.of(Math.max(0, pagina), Math.clamp(tamanho, 1, TAMANHO_MAX_PAGINA),
                Sort.by(Sort.Direction.DESC, "notificacao.criadoEm"));
        return destinatarioRepository.findByUsuarioId(usuarioAutenticado.get().getId(), pageable)
                .map(NotificacaoCaixaResponseDTO::de);
    }

    @Transactional(readOnly = true)
    public long contarNaoLidas() {
        return destinatarioRepository.countByUsuarioIdAndLidaEmIsNull(usuarioAutenticado.get().getId());
    }

    @Transactional
    public void marcarComoLida(Long notificacaoId) {
        NotificacaoDestinatario d = destinatarioRepository
                .findByNotificacaoIdAndUsuarioId(notificacaoId, usuarioAutenticado.get().getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Notificação não encontrada para o ID: " + notificacaoId));
        if (d.getLidaEm() == null) {
            d.setLidaEm(LocalDateTime.now(clock));
        }
    }

    @Transactional
    public int marcarTodasComoLidas() {
        return destinatarioRepository.marcarTodasComoLidas(usuarioAutenticado.get().getId(), LocalDateTime.now(clock));
    }
}
