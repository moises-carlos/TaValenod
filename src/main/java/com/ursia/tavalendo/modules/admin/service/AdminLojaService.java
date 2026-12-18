package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolve a loja informada na URL das rotas {@code /api/v1/admin/estabelecimentos/{id}/...}.
 * Só o ADMIN chega aqui (a checagem de papel fica no controller); este serviço garante que a
 * loja existe e está ativa antes de os serviços de produto e baixa agirem sobre ela.
 */
@Service
@RequiredArgsConstructor
public class AdminLojaService {

    private final EstabelecimentoRepository estabelecimentoRepository;

    @Transactional(readOnly = true)
    public Estabelecimento exigirLoja(Long estabelecimentoId) {
        return estabelecimentoRepository.findById(estabelecimentoId)
                .filter(Estabelecimento::getAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Estabelecimento não encontrado para o ID: " + estabelecimentoId));
    }

    /** Atalho para quando só o id validado interessa. */
    @Transactional(readOnly = true)
    public Long exigirLojaId(Long estabelecimentoId) {
        return exigirLoja(estabelecimentoId).getId();
    }
}
