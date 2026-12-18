package com.ursia.tavalendo.modules.rede.service;

import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.service.AcaoAdminService;
import com.ursia.tavalendo.modules.rede.dto.RedeRequestDTO;
import com.ursia.tavalendo.modules.rede.dto.RedeResponseDTO;
import com.ursia.tavalendo.modules.rede.model.Rede;
import com.ursia.tavalendo.modules.rede.repository.RedeRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Administração de redes (ADMIN): criação, listagem e vínculo de lojas, além da consulta
 * da própria rede pelo GERENTE_REDE.
 */
@Service
@RequiredArgsConstructor
public class RedeService {

    private final RedeRepository redeRepository;
    private final EstabelecimentoRepository estabelecimentoRepository;
    private final UsuarioAutenticado usuarioAutenticado;
    private final AcaoAdminService acaoAdminService;

    @Transactional
    public RedeResponseDTO criar(RedeRequestDTO dto) {
        Rede rede = redeRepository.save(Rede.builder().nome(dto.nome().trim()).build());
        acaoAdminService.registrar(TipoAcaoAdmin.REDE_CRIADA, AlvoAcaoAdmin.REDE, rede.getId(), null, rede.getNome());
        return RedeResponseDTO.deEntidade(rede, List.of());
    }

    @Transactional
    public RedeResponseDTO renomear(Long redeId, RedeRequestDTO dto) {
        Rede rede = buscarRedeAtiva(redeId);
        String antes = rede.getNome();
        rede.setNome(dto.nome().trim());
        redeRepository.save(rede);
        if (!antes.equals(rede.getNome())) {
            acaoAdminService.registrar(TipoAcaoAdmin.REDE_ATUALIZADA, AlvoAcaoAdmin.REDE, redeId, null,
                    "nome: " + antes + " -> " + rede.getNome());
        }
        return RedeResponseDTO.deEntidade(rede, estabelecimentoRepository.findByRedeIdAndAtivoTrue(redeId));
    }

    @Transactional(readOnly = true)
    public List<RedeResponseDTO> listar() {
        return redeRepository.findAll().stream()
                .filter(Rede::getAtivo)
                .map(r -> RedeResponseDTO.deEntidade(r, estabelecimentoRepository.findByRedeIdAndAtivoTrue(r.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public RedeResponseDTO buscar(Long redeId) {
        Rede rede = buscarRedeAtiva(redeId);
        return RedeResponseDTO.deEntidade(rede, estabelecimentoRepository.findByRedeIdAndAtivoTrue(redeId));
    }

    /** A rede do GERENTE_REDE logado, vinda do usuário e não de parâmetro do cliente. */
    @Transactional(readOnly = true)
    public RedeResponseDTO minhaRede() {
        return buscar(usuarioAutenticado.getRedeId());
    }

    @Transactional
    public RedeResponseDTO vincularEstabelecimento(Long redeId, Long estabelecimentoId) {
        Rede rede = buscarRedeAtiva(redeId);
        Estabelecimento loja = buscarLojaAtiva(estabelecimentoId);
        if (loja.getRede() != null && !loja.getRede().getId().equals(redeId)) {
            throw new RegraNegocioException("O estabelecimento já pertence a outra rede. Desvincule-o antes.");
        }
        loja.setRede(rede);
        estabelecimentoRepository.save(loja);
        acaoAdminService.registrar(TipoAcaoAdmin.LOJA_VINCULADA_REDE, AlvoAcaoAdmin.REDE, redeId,
                estabelecimentoId, loja.getNome() + " -> " + rede.getNome());
        return RedeResponseDTO.deEntidade(rede, estabelecimentoRepository.findByRedeIdAndAtivoTrue(redeId));
    }

    @Transactional
    public RedeResponseDTO desvincularEstabelecimento(Long redeId, Long estabelecimentoId) {
        Rede rede = buscarRedeAtiva(redeId);
        Estabelecimento loja = buscarLojaAtiva(estabelecimentoId);
        if (loja.getRede() == null || !loja.getRede().getId().equals(redeId)) {
            throw new RegraNegocioException("O estabelecimento não pertence a esta rede.");
        }
        loja.setRede(null);
        estabelecimentoRepository.save(loja);
        acaoAdminService.registrar(TipoAcaoAdmin.LOJA_DESVINCULADA_REDE, AlvoAcaoAdmin.REDE, redeId,
                estabelecimentoId, loja.getNome() + " saiu de " + rede.getNome());
        return RedeResponseDTO.deEntidade(rede, estabelecimentoRepository.findByRedeIdAndAtivoTrue(redeId));
    }

    private Rede buscarRedeAtiva(Long id) {
        return redeRepository.findById(id)
                .filter(Rede::getAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Rede não encontrada para o ID: " + id));
    }

    private Estabelecimento buscarLojaAtiva(Long id) {
        return estabelecimentoRepository.findById(id)
                .filter(Estabelecimento::getAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Estabelecimento não encontrado para o ID: " + id));
    }
}
