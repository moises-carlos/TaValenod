package com.ursia.tavalendo.security;

import com.ursia.tavalendo.exception.custom.AssinaturaSuspensaException;
import com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Verifica se o usuário pertence a uma loja com a assinatura suspensa ou desativada pelo ADMIN.
 * Usado no login, no refresh e a cada requisição autenticada, para que o bloqueio valha mesmo para
 * tokens já emitidos. Usuários sem loja (ADMIN, GERENTE_REDE) nunca são bloqueados por aqui.
 */
@Component
@RequiredArgsConstructor
public class VerificadorAssinatura {

    private final UsuarioRepository usuarioRepository;

    public boolean acessoSuspenso(String email) {
        return usuarioRepository.existsByEmailAndAtivoTrueAndEstabelecimentoSituacaoAssinatura(
                email, SituacaoAssinatura.SUSPENSA)
                || usuarioRepository.existsByEmailAndAtivoTrueAndEstabelecimentoAtivoFalse(email);
    }

    public void exigirAcessoLiberado(String email) {
        if (acessoSuspenso(email)) {
            throw new AssinaturaSuspensaException();
        }
    }
}
