package com.ursia.tavalendo.modules.admin.service;

import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.produto.dto.BaixaProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoResponseDTO;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.service.MovimentacaoBaixaService;
import com.ursia.tavalendo.modules.produto.service.ProdutoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Ações do ADMIN sobre os produtos de uma loja. Cuidar dos produtos é tarefa da loja: o ADMIN só
 * age quando precisa, e cada edição, baixa ou exclusão vai para o log de ações com o que mudou.
 * As regras (validade, situação, histórico de baixas) são as mesmas da loja.
 */
@Service
@RequiredArgsConstructor
public class AdminProdutoService {

    private final AdminLojaService adminLojaService;
    private final ProdutoService produtoService;
    private final MovimentacaoBaixaService movimentacaoBaixaService;
    private final AcaoAdminService acaoAdminService;

    @Transactional
    public ProdutoResponseDTO editar(Long estabelecimentoId, Long produtoId, ProdutoRequestDTO dto) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        Produto antes = produtoService.buscarProdutoAtivo(lojaId, produtoId);
        // Copia os valores antes de atualizar: a entidade é a mesma do contexto de persistência.
        String nome = antes.getNome();
        Integer quantidade = antes.getQuantidade();
        String validade = String.valueOf(antes.getDataValidade());
        String categoria = antes.getCategoria();
        String lote = antes.getLote();
        String codigo = antes.getCodigoBarras();
        BigDecimal custo = antes.getPrecoCusto();
        BigDecimal venda = antes.getPrecoVenda();

        ProdutoResponseDTO atualizado = produtoService.atualizar(lojaId, produtoId, dto);

        List<String> mudancas = new ArrayList<>();
        mudanca(mudancas, "nome", nome, dto.nome());
        mudanca(mudancas, "quantidade", quantidade, dto.quantidade());
        mudanca(mudancas, "validade", validade, String.valueOf(dto.dataValidade()));
        mudanca(mudancas, "categoria", categoria, dto.categoria());
        mudanca(mudancas, "lote", lote, dto.lote());
        mudanca(mudancas, "código", codigo, dto.codigoBarras());
        mudancaValor(mudancas, "custo", custo, dto.precoCusto());
        mudancaValor(mudancas, "venda", venda, dto.precoVenda());
        acaoAdminService.registrar(TipoAcaoAdmin.PRODUTO_EDITADO, AlvoAcaoAdmin.PRODUTO, produtoId, lojaId,
                nome + (mudancas.isEmpty() ? " (sem mudanças)" : ": " + String.join("; ", mudancas)));
        return atualizado;
    }

    @Transactional
    public void darBaixa(Long estabelecimentoId, Long produtoId, BaixaProdutoRequestDTO dto) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        Produto produto = produtoService.buscarProdutoAtivo(lojaId, produtoId);
        String nome = produto.getNome();
        int quantidade = dto.quantidade() != null ? dto.quantidade() : produto.getQuantidade();
        movimentacaoBaixaService.darBaixa(lojaId, produtoId, dto);
        acaoAdminService.registrar(TipoAcaoAdmin.PRODUTO_BAIXA, AlvoAcaoAdmin.PRODUTO, produtoId, lojaId,
                nome + ": " + quantidade + " un, motivo " + dto.motivo());
    }

    @Transactional
    public void excluir(Long estabelecimentoId, Long produtoId) {
        Long lojaId = adminLojaService.exigirLojaId(estabelecimentoId);
        Produto produto = produtoService.buscarProdutoAtivo(lojaId, produtoId);
        String descricao = produto.getNome() + " (" + produto.getQuantidade() + " un, validade "
                + produto.getDataValidade() + ")";
        produtoService.excluirNaLoja(lojaId, produtoId);
        acaoAdminService.registrar(TipoAcaoAdmin.PRODUTO_EXCLUIDO, AlvoAcaoAdmin.PRODUTO, produtoId, lojaId, descricao);
    }

    private static void mudanca(List<String> mudancas, String campo, Object antes, Object depois) {
        Object a = antes instanceof String s && s.isBlank() ? null : antes;
        Object d = depois instanceof String s && s.isBlank() ? null : depois;
        if (!Objects.equals(a, d)) {
            mudancas.add(campo + ": " + (a == null ? "-" : a) + " -> " + (d == null ? "-" : d));
        }
    }

    private static void mudancaValor(List<String> mudancas, String campo, BigDecimal antes, BigDecimal depois) {
        boolean iguais = antes == null ? depois == null : depois != null && antes.compareTo(depois) == 0;
        if (!iguais) {
            mudancas.add(campo + ": " + (antes == null ? "-" : antes) + " -> " + (depois == null ? "-" : depois));
        }
    }
}
