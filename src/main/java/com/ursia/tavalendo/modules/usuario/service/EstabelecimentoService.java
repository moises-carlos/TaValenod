package com.ursia.tavalendo.modules.usuario.service;

import com.ursia.tavalendo.core.base.ServiceGenericoAbstrato;
import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.service.AcaoAdminService;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.usuario.dto.AtualizarAssinaturaRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoResponseDTO;
import com.ursia.tavalendo.modules.usuario.dto.UsuarioResponseDTO;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Serviço responsável pelas regras de negócio do domínio de {@link Estabelecimento}.
 * Trata validações como a unicidade do CNPJ no sistema.
 */
@Service
public class EstabelecimentoService extends ServiceGenericoAbstrato<Estabelecimento, Long> {

    private final EstabelecimentoRepository estabelecimentoRepository;
    private final UsuarioAutenticado usuarioAutenticado;
    private final UsuarioRepository usuarioRepository;
    private final AcaoAdminService acaoAdminService;

    public EstabelecimentoService(
            EstabelecimentoRepository estabelecimentoRepository,
            UsuarioAutenticado usuarioAutenticado,
            UsuarioRepository usuarioRepository,
            AcaoAdminService acaoAdminService
    ) {
        super(estabelecimentoRepository);
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.usuarioAutenticado = usuarioAutenticado;
        this.usuarioRepository = usuarioRepository;
        this.acaoAdminService = acaoAdminService;
    }

    /**
     * Retorna o estabelecimento se o usuário logado for ADMIN, se ele pertencer ao próprio
     * estabelecimento ou se for GERENTE_REDE da rede da loja; caso contrário responde como não encontrado.
     */
    @Transactional(readOnly = true)
    public Estabelecimento buscarVisivelParaUsuarioLogado(Long id) {
        Usuario usuario = usuarioAutenticado.get();
        Estabelecimento estabelecimento = buscarPorId(id);
        boolean admin = usuario.getRole() == Role.ADMIN;
        boolean proprio = usuario.getEstabelecimento() != null
                && usuario.getEstabelecimento().getId().equals(id);
        boolean daMinhaRede = usuario.getRole() == Role.GERENTE_REDE
                && usuario.getRede() != null
                && estabelecimento.getRede() != null
                && estabelecimento.getRede().getId().equals(usuario.getRede().getId());
        if (!admin && !proprio && !daMinhaRede) {
            throw new RecursoNaoEncontradoException("Recurso não encontrado para o ID: " + id);
        }
        return estabelecimento;
    }

    /** Suspende ou reativa o acesso da loja (uso do ADMIN, conforme o pagamento da mensalidade). */
    @Transactional
    public EstabelecimentoResponseDTO atualizarAssinatura(Long id, AtualizarAssinaturaRequestDTO dto) {
        Estabelecimento estabelecimento = buscarPorId(id);
        String detalhes = "Situação: " + estabelecimento.getSituacaoAssinatura() + " -> " + dto.situacao()
                + "; vencimento: " + estabelecimento.getAssinaturaVenceEm() + " -> " + dto.venceEm();
        estabelecimento.setSituacaoAssinatura(dto.situacao());
        estabelecimento.setAssinaturaVenceEm(dto.venceEm());
        Estabelecimento salvo = estabelecimentoRepository.save(estabelecimento);
        acaoAdminService.registrar(TipoAcaoAdmin.ASSINATURA_ATUALIZADA, AlvoAcaoAdmin.ESTABELECIMENTO,
                id, id, detalhes);
        return EstabelecimentoResponseDTO.deEntidade(salvo);
    }

    /** Exclusão lógica da loja pelo ADMIN, registrada no log de ações. */
    @Override
    @Transactional
    public void deletar(Long id) {
        Estabelecimento estabelecimento = buscarPorId(id);
        super.deletar(id);
        acaoAdminService.registrar(TipoAcaoAdmin.ESTABELECIMENTO_EXCLUIDO, AlvoAcaoAdmin.ESTABELECIMENTO,
                id, id, estabelecimento.getNome());
    }

    /** Usuários ativos da loja (uso do ADMIN). */
    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> listarUsuarios(Long id) {
        buscarPorId(id);
        return usuarioRepository.findByEstabelecimentoIdAndAtivoTrueOrderByNomeAsc(id).stream()
                .map(UsuarioResponseDTO::deEntidade)
                .toList();
    }

    @Transactional
    public EstabelecimentoResponseDTO cadastrar(EstabelecimentoRequestDTO dto) {
        if (estabelecimentoRepository.existsByCnpj(dto.cnpj())) {
            throw new RegraNegocioException("Já existe um estabelecimento cadastrado com este CNPJ.");
        }

        Estabelecimento estabelecimento = Estabelecimento.builder()
                .nome(dto.nome())
                .cnpj(dto.cnpj())
                .telefone(dto.telefone())
                .endereco(dto.endereco())
                .build();

        Estabelecimento salvo = salvar(estabelecimento);
        acaoAdminService.registrar(TipoAcaoAdmin.ESTABELECIMENTO_CRIADO, AlvoAcaoAdmin.ESTABELECIMENTO,
                salvo.getId(), salvo.getId(), salvo.getNome() + " (CNPJ " + salvo.getCnpj() + ")");
        return EstabelecimentoResponseDTO.deEntidade(salvo);
    }
}