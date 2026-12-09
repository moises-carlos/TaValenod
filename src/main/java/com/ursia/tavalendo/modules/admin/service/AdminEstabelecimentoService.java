package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoRequestDTO;
import com.ursia.tavalendo.modules.usuario.dto.EstabelecimentoResponseDTO;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.service.EstabelecimentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Gestão das lojas pelo ADMIN: editar os dados, desativar e reativar. Loja desativada some do
 * painel e os usuários dela perdem o acesso até a reativação (ver VerificadorAssinatura).
 */
@Service
@RequiredArgsConstructor
public class AdminEstabelecimentoService {

    private final EstabelecimentoRepository estabelecimentoRepository;
    private final EstabelecimentoService estabelecimentoService;
    private final AcaoAdminService acaoAdminService;

    /** Lojas em ordem alfabética; com {@code incluirInativas}, também as desativadas. */
    @Transactional(readOnly = true)
    public List<EstabelecimentoResponseDTO> listar(boolean incluirInativas) {
        List<Estabelecimento> lojas = incluirInativas
                ? estabelecimentoRepository.findAllByOrderByNomeAsc()
                : estabelecimentoRepository.findByAtivoTrueOrderByNomeAsc();
        return lojas.stream().map(EstabelecimentoResponseDTO::deEntidade).toList();
    }

    /** Uma loja, ativa ou não. */
    @Transactional(readOnly = true)
    public EstabelecimentoResponseDTO buscar(Long id) {
        return EstabelecimentoResponseDTO.deEntidade(buscarQualquer(id));
    }

    @Transactional
    public EstabelecimentoResponseDTO atualizar(Long id, EstabelecimentoRequestDTO dto) {
        Estabelecimento loja = buscarQualquer(id);
        if (!loja.getAtivo()) {
            throw new RegraNegocioException("Reative a loja antes de editar os dados.");
        }
        if (estabelecimentoRepository.existsByCnpjAndIdNot(dto.cnpj(), id)) {
            throw new RegraNegocioException("Já existe outro estabelecimento cadastrado com este CNPJ.");
        }

        List<String> mudancas = new ArrayList<>();
        registrarMudanca(mudancas, "nome", loja.getNome(), dto.nome().trim());
        registrarMudanca(mudancas, "CNPJ", loja.getCnpj(), dto.cnpj());
        registrarMudanca(mudancas, "telefone", loja.getTelefone(), vazioParaNulo(dto.telefone()));
        registrarMudanca(mudancas, "endereço", loja.getEndereco(), vazioParaNulo(dto.endereco()));

        loja.setNome(dto.nome().trim());
        loja.setCnpj(dto.cnpj());
        loja.setTelefone(vazioParaNulo(dto.telefone()));
        loja.setEndereco(vazioParaNulo(dto.endereco()));
        Estabelecimento salva = estabelecimentoRepository.save(loja);

        if (!mudancas.isEmpty()) {
            acaoAdminService.registrar(TipoAcaoAdmin.ESTABELECIMENTO_ATUALIZADO, AlvoAcaoAdmin.ESTABELECIMENTO,
                    id, id, String.join("; ", mudancas));
        }
        return EstabelecimentoResponseDTO.deEntidade(salva);
    }

    /** Desativa a loja (exclusão lógica, já registrada no log pelo EstabelecimentoService). */
    @Transactional
    public EstabelecimentoResponseDTO desativar(Long id) {
        estabelecimentoService.deletar(id);
        return EstabelecimentoResponseDTO.deEntidade(buscarQualquer(id));
    }

    @Transactional
    public EstabelecimentoResponseDTO reativar(Long id) {
        Estabelecimento loja = buscarQualquer(id);
        if (loja.getAtivo()) {
            throw new RegraNegocioException("A loja já está ativa.");
        }
        loja.setAtivo(true);
        Estabelecimento salva = estabelecimentoRepository.save(loja);
        acaoAdminService.registrar(TipoAcaoAdmin.ESTABELECIMENTO_REATIVADO, AlvoAcaoAdmin.ESTABELECIMENTO,
                id, id, loja.getNome());
        return EstabelecimentoResponseDTO.deEntidade(salva);
    }

    private Estabelecimento buscarQualquer(Long id) {
        return estabelecimentoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Estabelecimento não encontrado para o ID: " + id));
    }

    private static void registrarMudanca(List<String> mudancas, String campo, String antes, String depois) {
        if (!Objects.equals(antes, depois)) {
            mudancas.add(campo + ": " + (antes == null ? "-" : antes) + " -> " + (depois == null ? "-" : depois));
        }
    }

    private static String vazioParaNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
