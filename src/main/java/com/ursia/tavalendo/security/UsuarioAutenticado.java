package com.ursia.tavalendo.security;

import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Componente que resolve o usuário autenticado e o seu escopo de acesso a partir do SecurityContext.
 * Usado pelos services para garantir isolamento, evitando que o cliente informe ids de
 * estabelecimento ou rede como fonte de verdade: o escopo vem sempre do usuário logado.
 * Usuários de loja enxergam um estabelecimento; o GERENTE_REDE enxerga as lojas ativas da sua rede.
 */
@Component
@RequiredArgsConstructor
public class UsuarioAutenticado {

    private final UsuarioRepository usuarioRepository;
    private final EstabelecimentoRepository estabelecimentoRepository;

    public Usuario get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return usuarioRepository.findByEmailAndAtivoTrue(email)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Usuário autenticado não encontrado: " + email));
    }

    public Long getEstabelecimentoId() {
        Usuario usuario = get();
        if (usuario.getEstabelecimento() == null) {
            throw new RegraNegocioException(
                    "Usuário não está vinculado a nenhum estabelecimento.");
        }
        return usuario.getEstabelecimento().getId();
    }

    /** Id da rede do GERENTE_REDE logado. */
    public Long getRedeId() {
        Usuario usuario = get();
        if (usuario.getRole() != Role.GERENTE_REDE || usuario.getRede() == null) {
            throw new RegraNegocioException("Usuário não está vinculado a nenhuma rede.");
        }
        return usuario.getRede().getId();
    }

    /** Lojas ativas da rede do GERENTE_REDE logado. */
    public List<Estabelecimento> getEstabelecimentosDaRede() {
        return estabelecimentoRepository.findByRedeIdAndAtivoTrue(getRedeId());
    }

    /**
     * Garante que o estabelecimento informado pertence à rede do usuário logado e está ativo.
     * Para qualquer outra loja responde como não encontrado, sem revelar que ela existe.
     */
    public Estabelecimento exigirEstabelecimentoDaRede(Long estabelecimentoId) {
        return getEstabelecimentosDaRede().stream()
                .filter(e -> e.getId().equals(estabelecimentoId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Estabelecimento não encontrado para o ID: " + estabelecimentoId));
    }
}
