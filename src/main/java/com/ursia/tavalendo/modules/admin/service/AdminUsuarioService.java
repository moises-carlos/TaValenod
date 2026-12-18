package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.admin.dto.AdminUsuarioResponseDTO;
import com.ursia.tavalendo.modules.admin.dto.AtualizarUsuarioAdminRequestDTO;
import com.ursia.tavalendo.modules.admin.dto.CriarUsuarioAdminRequestDTO;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.auth.repository.TokenRefreshRepository;
import com.ursia.tavalendo.modules.rede.model.Rede;
import com.ursia.tavalendo.modules.rede.repository.RedeRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import com.ursia.tavalendo.modules.usuario.service.AnonimizacaoUsuarioService;
import com.ursia.tavalendo.modules.usuario.service.UsuarioService;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Gestão de usuários pelo ADMIN: busca em todas as lojas, criação de qualquer perfil de loja ou de
 * rede, edição, nova senha, desativação e reativação. Outros ADMINs não são criados nem alterados
 * por aqui. Mudanças que afetam o acesso encerram as sessões do usuário.
 */
@Service
@RequiredArgsConstructor
public class AdminUsuarioService {

    /** Filtro por situação na busca. */
    public enum Situacao { ATIVOS, INATIVOS, TODOS }

    private final UsuarioRepository usuarioRepository;
    private final EstabelecimentoRepository estabelecimentoRepository;
    private final RedeRepository redeRepository;
    private final UsuarioService usuarioService;
    private final TokenRefreshRepository tokenRefreshRepository;
    private final PasswordEncoder passwordEncoder;
    private final AcaoAdminService acaoAdminService;
    private final UsuarioAutenticado usuarioAutenticado;

    /** Loja ou rede que o perfil exige, já validada. */
    private record Vinculo(Estabelecimento loja, Rede rede) {
        String descricao() {
            return loja != null ? "loja " + loja.getNome() : rede != null ? "rede " + rede.getNome() : "-";
        }
    }

    @Transactional(readOnly = true)
    public Page<AdminUsuarioResponseDTO> buscar(String termo, Role role, Long estabelecimentoId, Long redeId,
                                                Situacao situacao, Pageable pageable) {
        Specification<Usuario> filtro = (root, query, cb) -> cb.conjunction();
        if (termo != null && !termo.isBlank()) {
            String like = "%" + termo.trim().toLowerCase() + "%";
            filtro = filtro.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("nome")), like), cb.like(cb.lower(root.get("email")), like)));
        }
        if (role != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("role"), role));
        }
        if (estabelecimentoId != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("estabelecimento").get("id"), estabelecimentoId));
        }
        if (redeId != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("rede").get("id"), redeId));
        }
        Situacao s = situacao == null ? Situacao.ATIVOS : situacao;
        if (s != Situacao.TODOS) {
            boolean ativo = s == Situacao.ATIVOS;
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("ativo"), ativo));
        }
        return usuarioRepository.findAll(filtro, pageable).map(AdminUsuarioResponseDTO::de);
    }

    @Transactional(readOnly = true)
    public AdminUsuarioResponseDTO buscarPorId(Long id) {
        return AdminUsuarioResponseDTO.de(buscarQualquer(id));
    }

    @Transactional
    public AdminUsuarioResponseDTO criar(CriarUsuarioAdminRequestDTO dto) {
        String email = dto.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmailAndAtivoTrue(email)) {
            throw new RegraNegocioException("Já existe um usuário cadastrado com este e-mail.");
        }
        Vinculo vinculo = validarPerfil(dto.role(), dto.estabelecimentoId(), dto.redeId());
        Usuario salvo = usuarioRepository.save(Usuario.builder()
                .nome(dto.nome().trim())
                .email(email)
                .senha(passwordEncoder.encode(dto.senha()))
                .role(dto.role())
                .estabelecimento(vinculo.loja())
                .rede(vinculo.rede())
                .build());
        acaoAdminService.registrar(TipoAcaoAdmin.USUARIO_CRIADO, AlvoAcaoAdmin.USUARIO, salvo.getId(),
                vinculo.loja() != null ? vinculo.loja().getId() : null,
                email + " como " + dto.role() + " na " + vinculo.descricao());
        return AdminUsuarioResponseDTO.de(salvo);
    }

    @Transactional
    public AdminUsuarioResponseDTO atualizar(Long id, AtualizarUsuarioAdminRequestDTO dto) {
        Usuario usuario = exigirAlteravel(id);
        if (!usuario.getAtivo()) {
            throw new RegraNegocioException("Reative o usuário antes de editá-lo.");
        }
        Vinculo vinculo = validarPerfil(dto.role(), dto.estabelecimentoId(), dto.redeId());

        Long lojaAntes = usuario.getEstabelecimento() != null ? usuario.getEstabelecimento().getId() : null;
        Long redeAntes = usuario.getRede() != null ? usuario.getRede().getId() : null;
        Long lojaDepois = vinculo.loja() != null ? vinculo.loja().getId() : null;
        Long redeDepois = vinculo.rede() != null ? vinculo.rede().getId() : null;
        boolean mudouAcesso = usuario.getRole() != dto.role()
                || !Objects.equals(lojaAntes, lojaDepois) || !Objects.equals(redeAntes, redeDepois);

        List<String> mudancas = new ArrayList<>();
        if (!usuario.getNome().equals(dto.nome().trim())) {
            mudancas.add("nome: " + usuario.getNome() + " -> " + dto.nome().trim());
        }
        if (usuario.getRole() != dto.role()) {
            mudancas.add("perfil: " + usuario.getRole() + " -> " + dto.role());
        }
        if (!Objects.equals(lojaAntes, lojaDepois) || !Objects.equals(redeAntes, redeDepois)) {
            mudancas.add("vínculo -> " + vinculo.descricao());
        }

        usuario.setNome(dto.nome().trim());
        usuario.setRole(dto.role());
        usuario.setEstabelecimento(vinculo.loja());
        usuario.setRede(vinculo.rede());
        Usuario salvo = usuarioRepository.save(usuario);
        if (mudouAcesso) {
            // O perfil vai no token: as sessões abertas precisam entrar de novo com o perfil novo.
            tokenRefreshRepository.revogarTodosDoUsuario(id);
        }
        if (!mudancas.isEmpty()) {
            acaoAdminService.registrar(TipoAcaoAdmin.USUARIO_ATUALIZADO, AlvoAcaoAdmin.USUARIO, id,
                    lojaDepois != null ? lojaDepois : lojaAntes, usuario.getEmail() + ": " + String.join("; ", mudancas));
        }
        return AdminUsuarioResponseDTO.de(salvo);
    }

    @Transactional
    public void redefinirSenha(Long id, String senha) {
        Usuario usuario = exigirAlteravel(id);
        if (!usuario.getAtivo()) {
            throw new RegraNegocioException("Reative o usuário antes de trocar a senha.");
        }
        usuario.setSenha(passwordEncoder.encode(senha));
        usuarioRepository.save(usuario);
        tokenRefreshRepository.revogarTodosDoUsuario(id);
        acaoAdminService.registrar(TipoAcaoAdmin.USUARIO_SENHA_REDEFINIDA, AlvoAcaoAdmin.USUARIO, id,
                usuario.getEstabelecimento() != null ? usuario.getEstabelecimento().getId() : null, usuario.getEmail());
    }

    @Transactional
    public AdminUsuarioResponseDTO desativar(Long id) {
        Usuario usuario = exigirAlteravel(id);
        if (!usuario.getAtivo()) {
            throw new RegraNegocioException("O usuário já está desativado.");
        }
        // Exclusão lógica e log ficam no UsuarioService; aqui também se encerram as sessões.
        usuarioService.deletar(id);
        tokenRefreshRepository.revogarTodosDoUsuario(id);
        return AdminUsuarioResponseDTO.de(buscarQualquer(id));
    }

    @Transactional
    public AdminUsuarioResponseDTO reativar(Long id) {
        Usuario usuario = exigirAlteravel(id);
        if (usuario.getAtivo()) {
            throw new RegraNegocioException("O usuário já está ativo.");
        }
        if (usuario.getEmail().endsWith(AnonimizacaoUsuarioService.DOMINIO_ANONIMO)) {
            throw new RegraNegocioException("Os dados deste usuário já foram apagados (LGPD). Crie um usuário novo.");
        }
        if (usuarioRepository.existsByEmailAndAtivoTrue(usuario.getEmail())) {
            throw new RegraNegocioException("Outro usuário ativo já usa este e-mail.");
        }
        if (usuario.getEstabelecimento() != null && !usuario.getEstabelecimento().getAtivo()) {
            throw new RegraNegocioException("A loja deste usuário está desativada. Reative a loja ou mude o usuário de loja.");
        }
        if (usuario.getRede() != null && !usuario.getRede().getAtivo()) {
            throw new RegraNegocioException("A rede deste usuário está desativada.");
        }
        usuario.setAtivo(true);
        Usuario salvo = usuarioRepository.save(usuario);
        acaoAdminService.registrar(TipoAcaoAdmin.USUARIO_REATIVADO, AlvoAcaoAdmin.USUARIO, id,
                usuario.getEstabelecimento() != null ? usuario.getEstabelecimento().getId() : null, usuario.getEmail());
        return AdminUsuarioResponseDTO.de(salvo);
    }

    private Vinculo validarPerfil(Role role, Long estabelecimentoId, Long redeId) {
        return switch (role) {
            case ADMIN -> throw new RegraNegocioException("Administradores não são criados nem promovidos por aqui.");
            case GERENTE, OPERADOR -> {
                if (estabelecimentoId == null) {
                    throw new RegraNegocioException("Escolha a loja do usuário.");
                }
                Estabelecimento loja = estabelecimentoRepository.findById(estabelecimentoId)
                        .filter(Estabelecimento::getAtivo)
                        .orElseThrow(() -> new RecursoNaoEncontradoException(
                                "Estabelecimento não encontrado para o ID: " + estabelecimentoId));
                yield new Vinculo(loja, null);
            }
            case GERENTE_REDE -> {
                if (redeId == null) {
                    throw new RegraNegocioException("Escolha a rede do gerente de rede.");
                }
                Rede rede = redeRepository.findById(redeId)
                        .filter(Rede::getAtivo)
                        .orElseThrow(() -> new RecursoNaoEncontradoException("Rede não encontrada para o ID: " + redeId));
                yield new Vinculo(null, rede);
            }
        };
    }

    /** Usuário que o ADMIN pode alterar: não é ADMIN nem ele mesmo. */
    private Usuario exigirAlteravel(Long id) {
        Usuario usuario = buscarQualquer(id);
        if (usuario.getRole() == Role.ADMIN) {
            throw new RegraNegocioException("Administradores não podem ser alterados por aqui.");
        }
        if (usuario.getId().equals(usuarioAutenticado.get().getId())) {
            throw new RegraNegocioException("Você não pode alterar a própria conta por aqui.");
        }
        return usuario;
    }

    private Usuario buscarQualquer(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado para o ID: " + id));
    }
}
