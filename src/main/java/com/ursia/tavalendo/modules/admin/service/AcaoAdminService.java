package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.modules.admin.dto.AcaoAdminResponseDTO;
import com.ursia.tavalendo.modules.admin.model.AcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.repository.AcaoAdminRepository;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Registra e consulta o log de ações do ADMIN. O registro roda na mesma transação da ação:
 * se a ação falhar e for desfeita, o log também é.
 */
@Service
@RequiredArgsConstructor
public class AcaoAdminService {

    static final String AUTOR_SISTEMA = "sistema";
    private static final int TAMANHO_MAX_DETALHES = 500;

    private final AcaoAdminRepository acaoAdminRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;

    @Transactional
    public void registrar(TipoAcaoAdmin acao, AlvoAcaoAdmin alvoTipo, Long alvoId,
                          Long estabelecimentoId, String detalhes) {
        String email = emailAutenticado();
        Long usuarioId = AUTOR_SISTEMA.equals(email) ? null
                : usuarioRepository.findByEmailAndAtivoTrue(email).map(Usuario::getId).orElse(null);

        acaoAdminRepository.save(AcaoAdmin.builder()
                .usuarioId(usuarioId)
                .usuarioEmail(email)
                .acao(acao)
                .alvoTipo(alvoTipo)
                .alvoId(alvoId)
                .estabelecimentoId(estabelecimentoId)
                .detalhes(limitar(detalhes))
                .criadoEm(LocalDateTime.now(clock))
                .build());
    }

    /** Histórico paginado, opcionalmente filtrado por loja e por tipo de ação. */
    @Transactional(readOnly = true)
    public Page<AcaoAdminResponseDTO> buscar(Long estabelecimentoId, TipoAcaoAdmin acao, Pageable pageable) {
        return buscar(estabelecimentoId, acao, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<AcaoAdminResponseDTO> buscar(Long estabelecimentoId, TipoAcaoAdmin acao, AlvoAcaoAdmin alvoTipo,
                                             Pageable pageable) {
        Specification<AcaoAdmin> filtro = (root, query, cb) -> cb.conjunction();
        if (alvoTipo != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("alvoTipo"), alvoTipo));
        }
        if (estabelecimentoId != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("estabelecimentoId"), estabelecimentoId));
        }
        if (acao != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("acao"), acao));
        }
        return acaoAdminRepository.findAll(filtro, pageable).map(AcaoAdminResponseDTO::deEntidade);
    }

    private String emailAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null || auth.getName() == null || "anonymousUser".equals(auth.getName())
                ? AUTOR_SISTEMA : auth.getName();
    }

    private String limitar(String texto) {
        if (texto == null) return null;
        return texto.length() <= TAMANHO_MAX_DETALHES ? texto : texto.substring(0, TAMANHO_MAX_DETALHES - 1) + "…";
    }
}
