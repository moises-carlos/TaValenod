package com.ursia.tavalendo.modules.usuario.service;

import com.ursia.tavalendo.core.base.ServiceGenericoAbstrato;
import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoResponseDTO;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço responsável pelas regras de negócio do domínio de {@link Estabelecimento}.
 * Trata validações como a unicidade do CNPJ no sistema.
 */
@Service
public class EstabelecimentoService extends ServiceGenericoAbstrato<Estabelecimento, Long> {

    private final EstabelecimentoRepository estabelecimentoRepository;
    private final UsuarioAutenticado usuarioAutenticado;

    public EstabelecimentoService(
            EstabelecimentoRepository estabelecimentoRepository,
            UsuarioAutenticado usuarioAutenticado
    ) {
        super(estabelecimentoRepository);
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.usuarioAutenticado = usuarioAutenticado;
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

        return EstabelecimentoResponseDTO.deEntidade(salvar(estabelecimento));
    }
}