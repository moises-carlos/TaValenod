package com.ursia.tavalendo.modules.rede.service;

import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.produto.service.MovimentacaoBaixaService;
import com.ursia.tavalendo.modules.rede.dto.TransferenciaResponseDTO;
import com.ursia.tavalendo.modules.rede.dto.TransferirProdutoRequestDTO;
import com.ursia.tavalendo.modules.rede.model.TransferenciaProduto;
import com.ursia.tavalendo.modules.rede.repository.TransferenciaProdutoRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Transferência de produtos entre lojas da mesma rede, feita pelo GERENTE_REDE.
 * Origem e destino são validados contra as lojas da rede do usuário logado; qualquer
 * outra loja ou produto responde como não encontrado. A saída da origem vira uma baixa com
 * motivo TRANSFERIDO e a entrada no destino soma em produto equivalente ou cria um novo.
 */
@Service
@RequiredArgsConstructor
public class TransferenciaProdutoService {

    private final UsuarioAutenticado usuarioAutenticado;
    private final ProdutoRepository produtoRepository;
    private final MovimentacaoBaixaService movimentacaoBaixaService;
    private final TransferenciaProdutoRepository transferenciaRepository;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    @Transactional
    public TransferenciaResponseDTO transferir(TransferirProdutoRequestDTO dto) {
        Long redeId = usuarioAutenticado.getRedeId();
        Estabelecimento destino = usuarioAutenticado.exigirEstabelecimentoDaRede(dto.estabelecimentoDestinoId());

        Produto origem = produtoRepository.findById(dto.produtoId())
                .filter(Produto::getAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado para o ID: " + dto.produtoId()));
        Estabelecimento lojaOrigem = usuarioAutenticado.exigirEstabelecimentoDaRede(origem.getEstabelecimento().getId());

        if (lojaOrigem.getId().equals(destino.getId())) {
            throw new RegraNegocioException("A loja de destino deve ser diferente da loja de origem.");
        }

        // Valida o estoque antes de qualquer escrita.
        if (dto.quantidade() > origem.getQuantidade()) {
            throw new RegraNegocioException("A quantidade (" + dto.quantidade()
                    + ") é maior que o estoque disponível na origem (" + origem.getQuantidade() + ").");
        }

        Produto produtoDestino = receberNoDestino(origem, destino, dto.quantidade());
        movimentacaoBaixaService.registrarBaixa(origem, MotivoBaixa.TRANSFERIDO, dto.quantidade());

        meterRegistry.counter("tavalendo.transferencias").increment();
        TransferenciaProduto transferencia = transferenciaRepository.save(TransferenciaProduto.builder()
                .redeId(redeId)
                .estabelecimentoOrigemId(lojaOrigem.getId())
                .estabelecimentoOrigemNome(lojaOrigem.getNome())
                .estabelecimentoDestinoId(destino.getId())
                .estabelecimentoDestinoNome(destino.getNome())
                .produtoOrigemId(origem.getId())
                .produtoDestinoId(produtoDestino.getId())
                .produtoNome(origem.getNome())
                .quantidade(dto.quantidade())
                .dataTransferencia(LocalDate.now(clock))
                .build());
        return TransferenciaResponseDTO.deEntidade(transferencia);
    }

    @Transactional(readOnly = true)
    public Page<TransferenciaResponseDTO> listar(Pageable pageable) {
        return transferenciaRepository.findByRedeId(usuarioAutenticado.getRedeId(), pageable)
                .map(TransferenciaResponseDTO::deEntidade);
    }

    /** Soma o estoque num produto equivalente do destino (mesmo código, lote e validade) ou cria um novo. */
    private Produto receberNoDestino(Produto origem, Estabelecimento destino, int quantidade) {
        if (origem.getCodigoBarras() != null) {
            var equivalente = produtoRepository.findFirstByEstabelecimentoIdAndCodigoBarrasAndLoteAndDataValidadeAndAtivoTrue(
                    destino.getId(), origem.getCodigoBarras(), origem.getLote(), origem.getDataValidade());
            if (equivalente.isPresent()) {
                Produto existente = equivalente.get();
                existente.setQuantidade(existente.getQuantidade() + quantidade);
                return produtoRepository.save(existente);
            }
        }
        return produtoRepository.save(Produto.builder()
                .nome(origem.getNome())
                .categoria(origem.getCategoria())
                .codigoBarras(origem.getCodigoBarras())
                .lote(origem.getLote())
                .quantidade(quantidade)
                .precoCusto(origem.getPrecoCusto())
                .precoVenda(origem.getPrecoVenda())
                .dataValidade(origem.getDataValidade())
                .situacaoValidade(origem.getSituacaoValidade())
                .estabelecimento(destino)
                .build());
    }
}
