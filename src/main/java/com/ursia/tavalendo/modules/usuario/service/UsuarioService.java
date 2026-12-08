package com.ursia.tavalendo.modules.usuario.service;

import com.ursia.tavalendo.core.base.ServiceGenericoAbstrato;
import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.service.AcaoAdminService;
import com.ursia.tavalendo.modules.rede.model.Rede;
import com.ursia.tavalendo.modules.rede.repository.RedeRepository;
import com.ursia.tavalendo.modules.usuario.dto.CriarGerenteRedeRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.CriarGerenteRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.CriarOperadorRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.UsuarioResponseDTO;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço responsável pelas regras de negócio do domínio de Usuario.
 * Gerencia criação de GERENTE (pelo ADMIN do sistema) e
 * criação de OPERADOR/GERENTE (pelo GERENTE do estabelecimento).
 */
@Service
public class UsuarioService extends ServiceGenericoAbstrato<Usuario, Long> {

    private final UsuarioRepository usuarioRepository;
    private final EstabelecimentoRepository estabelecimentoRepository;
    private final RedeRepository redeRepository;
    private final PasswordEncoder passwordEncoder;
    private final AcaoAdminService acaoAdminService;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            EstabelecimentoRepository estabelecimentoRepository,
            RedeRepository redeRepository,
            PasswordEncoder passwordEncoder,
            AcaoAdminService acaoAdminService
    ) {
        super(usuarioRepository);
        this.usuarioRepository = usuarioRepository;
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.redeRepository = redeRepository;
        this.passwordEncoder = passwordEncoder;
        this.acaoAdminService = acaoAdminService;
    }

    /** Exclusão lógica de usuário pelo ADMIN, registrada no log de ações. */
    @Override
    @Transactional
    public void deletar(Long id) {
        Usuario usuario = buscarPorId(id);
        Long lojaId = usuario.getEstabelecimento() != null ? usuario.getEstabelecimento().getId() : null;
        super.deletar(id);
        acaoAdminService.registrar(TipoAcaoAdmin.USUARIO_EXCLUIDO, AlvoAcaoAdmin.USUARIO,
                id, lojaId, usuario.getEmail() + " (" + usuario.getRole() + ")");
    }

    @Transactional
    public UsuarioResponseDTO criarGerenteRede(CriarGerenteRedeRequestDTO dto) {
        validarEmailUnico(dto.email());

        Rede rede = redeRepository.findById(dto.redeId())
                .filter(Rede::getAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Rede não encontrada para o ID: " + dto.redeId()));

        Usuario gerenteRede = Usuario.builder()
                .nome(dto.nome())
                .email(normalizar(dto.email()))
                .senha(passwordEncoder.encode(dto.senha()))
                .role(Role.GERENTE_REDE)
                .rede(rede)
                .build();

        Usuario salvo = salvar(gerenteRede);
        acaoAdminService.registrar(TipoAcaoAdmin.GERENTE_REDE_CRIADO, AlvoAcaoAdmin.USUARIO,
                salvo.getId(), null, salvo.getEmail() + " na rede " + rede.getNome());
        return UsuarioResponseDTO.deEntidade(salvo);
    }

    @Transactional
    public UsuarioResponseDTO criarGerente(CriarGerenteRequestDTO dto) {
        validarEmailUnico(dto.email());

        Estabelecimento estabelecimento = estabelecimentoRepository
                .findById(dto.estabelecimentoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Estabelecimento não encontrado para o ID: " + dto.estabelecimentoId()));

        Usuario gerente = Usuario.builder()
                .nome(dto.nome())
                .email(normalizar(dto.email()))
                .senha(passwordEncoder.encode(dto.senha()))
                .role(Role.GERENTE)
                .estabelecimento(estabelecimento)
                .build();

        Usuario salvo = salvar(gerente);
        acaoAdminService.registrar(TipoAcaoAdmin.GERENTE_CRIADO, AlvoAcaoAdmin.USUARIO,
                salvo.getId(), estabelecimento.getId(), salvo.getEmail());
        return UsuarioResponseDTO.deEntidade(salvo);
    }

    @Transactional
    public UsuarioResponseDTO criarUsuarioNaLoja(
            CriarOperadorRequestDTO dto,
            Long estabelecimentoId,
            Role role
    ) {
        validarEmailUnico(dto.email());

        Estabelecimento estabelecimento = estabelecimentoRepository
                .findById(estabelecimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Estabelecimento não encontrado para o ID: " + estabelecimentoId));

        Usuario usuario = Usuario.builder()
                .nome(dto.nome())
                .email(normalizar(dto.email()))
                .senha(passwordEncoder.encode(dto.senha()))
                .role(role)
                .estabelecimento(estabelecimento)
                .build();

        return UsuarioResponseDTO.deEntidade(salvar(usuario));
    }

    private void validarEmailUnico(String email) {
        if (usuarioRepository.existsByEmailAndAtivoTrue(normalizar(email))) {
            throw new RegraNegocioException("Já existe um usuário cadastrado com este e-mail.");
        }
    }

    @Transactional(readOnly = true)
    public Long buscarEstabelecimentoIdPorEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmailAndAtivoTrue(email)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + email));

        if (usuario.getEstabelecimento() == null) {
            throw new RegraNegocioException("Usuário não está vinculado a nenhum estabelecimento.");
        }

        return usuario.getEstabelecimento().getId();
    }

    private String normalizar(String email) {
        return email.trim().toLowerCase();
    }
}