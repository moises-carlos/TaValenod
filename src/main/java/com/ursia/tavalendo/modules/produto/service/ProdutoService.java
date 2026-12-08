package com.ursia.tavalendo.modules.produto.service;

import com.ursia.tavalendo.core.base.ServiceGenericoAbstrato;
import com.ursia.tavalendo.core.utils.DataUtils;
import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.produto.dto.FiltroProdutoDTO;
import com.ursia.tavalendo.modules.produto.dto.BaixaProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.DashboardResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoCatalogoResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoRequestDTO;
import com.ursia.tavalendo.modules.produto.dto.ProdutoResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ResumoSituacaoDTO;
import com.ursia.tavalendo.modules.produto.model.MotivoBaixa;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.produto.specification.ProdutoSpecification;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Serviço responsável pelas regras de negócio do domínio de Produto.
 * Todas as operações são isoladas por estabelecimento: as versões sem {@code estabelecimentoId}
 * usam a loja do usuário autenticado; as que recebem o id servem às rotas do ADMIN, que
 * validam a loja da URL antes de chamar.
 */
@Service
public class ProdutoService extends ServiceGenericoAbstrato<Produto, Long> {

    @Value("${tavalendo.validade.dias-critico}")
    private long limiteCriticoDias;

    @Value("${tavalendo.validade.dias-atencao}")
    private long limiteAtencaoDias;

    private final ProdutoRepository produtoRepository;
    private final EstabelecimentoRepository estabelecimentoRepository;
    private final UsuarioAutenticado usuarioAutenticado;
    private final CatalogoExternoService catalogoExternoService;
    private final Clock clock;
    private final RegistradorBaixa registradorBaixa;

    public ProdutoService(
            ProdutoRepository produtoRepository,
            EstabelecimentoRepository estabelecimentoRepository,
            UsuarioAutenticado usuarioAutenticado,
            CatalogoExternoService catalogoExternoService,
            Clock clock,
            RegistradorBaixa registradorBaixa
    ) {
        super(produtoRepository);
        this.produtoRepository = produtoRepository;
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.usuarioAutenticado = usuarioAutenticado;
        this.catalogoExternoService = catalogoExternoService;
        this.clock = clock;
        this.registradorBaixa = registradorBaixa;
    }

    @Transactional
    public ProdutoResponseDTO cadastrar(ProdutoRequestDTO dto) {
        Produto produto = montarProduto(dto, estabelecimentoDoUsuario());
        return ProdutoResponseDTO.deEntidade(salvar(produto), clock);
    }

    /**
     * Cadastra vários produtos de uma vez na loja do usuário (importação por CSV):
     * a loja é buscada uma única vez e os produtos são gravados juntos.
     */
    @Transactional
    public int cadastrarEmLote(List<ProdutoRequestDTO> dtos) {
        Estabelecimento estabelecimento = estabelecimentoDoUsuario();
        List<Produto> produtos = dtos.stream().map(dto -> montarProduto(dto, estabelecimento)).toList();
        produtos.forEach(this::antesDeSalvar);
        produtoRepository.saveAll(produtos);
        return produtos.size();
    }

    private Estabelecimento estabelecimentoDoUsuario() {
        Long estabelecimentoId = usuarioAutenticado.getEstabelecimentoId();
        return estabelecimentoRepository
                .findById(estabelecimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Estabelecimento não encontrado para o ID: " + estabelecimentoId));
    }

    private Produto montarProduto(ProdutoRequestDTO dto, Estabelecimento estabelecimento) {
        return Produto.builder()
                .nome(dto.nome())
                .categoria(dto.categoria())
                .codigoBarras(dto.codigoBarras())
                .lote(dto.lote())
                .quantidade(dto.quantidade())
                .precoCusto(dto.precoCusto())
                .precoVenda(dto.precoVenda())
                .dataValidade(dto.dataValidade())
                .estabelecimento(estabelecimento)
                .build();
    }

    /** Busca um produto ativo garantindo que pertence ao estabelecimento do usuário logado. */
    Produto buscarProdutoAtivoDaLoja(Long id) {
        return buscarProdutoAtivo(usuarioAutenticado.getEstabelecimentoId(), id);
    }

    /**
     * Busca um produto ativo garantindo que pertence ao estabelecimento informado.
     * Os métodos que recebem {@code estabelecimentoId} não checam quem está logado: quem chama
     * (a loja, pelo usuário autenticado, ou o ADMIN, pela loja da URL) já validou o escopo.
     */
    public Produto buscarProdutoAtivo(Long estabelecimentoId, Long id) {
        return produtoRepository.findById(id)
                .filter(Produto::getAtivo)
                .filter(p -> p.getEstabelecimento().getId().equals(estabelecimentoId))
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Produto não encontrado para o ID: " + id));
    }

    @Transactional(readOnly = true)
    public ProdutoResponseDTO buscarDaLoja(Long id) {
        return buscarNaLoja(usuarioAutenticado.getEstabelecimentoId(), id);
    }

    @Transactional(readOnly = true)
    public ProdutoResponseDTO buscarNaLoja(Long estabelecimentoId, Long id) {
        return ProdutoResponseDTO.deEntidade(buscarProdutoAtivo(estabelecimentoId, id), clock);
    }

    @Transactional
    public void excluirDaLoja(Long id) {
        excluirNaLoja(usuarioAutenticado.getEstabelecimentoId(), id);
    }

    @Transactional
    public void excluirNaLoja(Long estabelecimentoId, Long id) {
        Produto produto = buscarProdutoAtivo(estabelecimentoId, id);
        produto.setAtivo(false);
        produtoRepository.save(produto);
    }

    @Transactional(readOnly = true)
    public DashboardResponseDTO obterResumoDashboard() {
        return obterResumoDashboard(usuarioAutenticado.getEstabelecimentoId());
    }

    @Transactional(readOnly = true)
    public DashboardResponseDTO obterResumoDashboard(Long estabelecimentoId) {
        // Uma consulta agrupada por situação (antes eram seis: total, uma por situação e o valor).
        List<ResumoSituacaoDTO> resumo = produtoRepository.resumirPorSituacao(estabelecimentoId);
        Map<SituacaoValidade, Long> contagem = new EnumMap<>(SituacaoValidade.class);
        long total = 0;
        BigDecimal valorEmRisco = BigDecimal.ZERO;
        for (ResumoSituacaoDTO r : resumo) {
            total += r.total();
            if (r.situacao() != null) {
                contagem.put(r.situacao(), r.total());
            }
            if (r.situacao() != SituacaoValidade.OK && r.valorCusto() != null) {
                valorEmRisco = valorEmRisco.add(r.valorCusto());
            }
        }

        return new DashboardResponseDTO(total,
                contagem.getOrDefault(SituacaoValidade.OK, 0L),
                contagem.getOrDefault(SituacaoValidade.ATENCAO, 0L),
                contagem.getOrDefault(SituacaoValidade.CRITICO, 0L),
                contagem.getOrDefault(SituacaoValidade.VENCIDO, 0L),
                valorEmRisco);
    }

    @Override
    protected void antesDeSalvar(Produto produto) {
        if (produto.getDataValidade() != null) {
            produto.setSituacaoValidade(calcularSituacaoValidade(produto.getDataValidade()));
        }
    }

    public SituacaoValidade calcularSituacaoValidade(LocalDate dataValidade) {
        long diasRestantes = DataUtils.diasParaVencimento(dataValidade, clock);

        if (diasRestantes < 0) return SituacaoValidade.VENCIDO;
        if (diasRestantes <= limiteCriticoDias) return SituacaoValidade.CRITICO;
        if (diasRestantes <= limiteAtencaoDias) return SituacaoValidade.ATENCAO;
        return SituacaoValidade.OK;
    }

    @Transactional
    public ProdutoResponseDTO atualizar(Long id, ProdutoRequestDTO dto) {
        return atualizar(usuarioAutenticado.getEstabelecimentoId(), id, dto);
    }

    @Transactional
    public ProdutoResponseDTO atualizar(Long estabelecimentoId, Long id, ProdutoRequestDTO dto) {
        Produto produto = buscarProdutoAtivo(estabelecimentoId, id);

        produto.setNome(dto.nome());
        produto.setCodigoBarras(dto.codigoBarras());
        produto.setLote(dto.lote());
        produto.setCategoria(dto.categoria());
        produto.setPrecoCusto(dto.precoCusto());
        produto.setPrecoVenda(dto.precoVenda());
        produto.setDataValidade(dto.dataValidade());
        produto.setSituacaoValidade(calcularSituacaoValidade(dto.dataValidade()));

        // Aumentar é reposição. Reduzir pela edição vira uma baixa AJUSTE no histórico,
        // para nenhuma saída de estoque sumir sem registro (perdas devem usar /baixa).
        int diferenca = produto.getQuantidade() - dto.quantidade();
        if (diferenca > 0) {
            registradorBaixa.registrar(produto, MotivoBaixa.AJUSTE, diferenca);
        } else {
            produto.setQuantidade(dto.quantidade());
        }

        return ProdutoResponseDTO.deEntidade(produtoRepository.save(produto), clock);
    }

    @Transactional(readOnly = true)
    public Page<ProdutoResponseDTO> buscar(FiltroProdutoDTO filtro, Pageable pageable) {
        return buscar(usuarioAutenticado.getEstabelecimentoId(), filtro, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ProdutoResponseDTO> buscar(Long estabelecimentoId, FiltroProdutoDTO filtro, Pageable pageable) {
        return produtoRepository.findAll(
                ProdutoSpecification.filtrar(estabelecimentoId, filtro),
                pageable
        ).map(p -> ProdutoResponseDTO.deEntidade(p, clock));
    }

    @Transactional(readOnly = true)
    public List<ProdutoResponseDTO> listarAlertas() {
        return listarAlertas(usuarioAutenticado.getEstabelecimentoId());
    }

    @Transactional(readOnly = true)
    public List<ProdutoResponseDTO> listarAlertas(Long estabelecimentoId) {
        return produtoRepository
                .findByEstabelecimentoIdAndSituacaoValidadeNotAndAtivoTrueOrderByDataValidadeAsc(
                        estabelecimentoId, SituacaoValidade.OK)
                .stream()
                .map(p -> ProdutoResponseDTO.deEntidade(p, clock))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProdutoCatalogoResponseDTO buscarPorCodigoBarras(String codigoBarras) {
        if (codigoBarras == null || codigoBarras.isBlank()) {
            throw new RegraNegocioException("O código de barras deve ser informado.");
        }
        String codigoLimpo = codigoBarras.trim();
        Long estabelecimentoId = usuarioAutenticado.getEstabelecimentoId();

        // 1. Prioridade: histórico cadastrado no próprio estabelecimento
        Optional<Produto> produtoLocal = produtoRepository
                .findFirstByEstabelecimentoIdAndCodigoBarrasOrderByAtivoDescCriadoEmDesc(
                        estabelecimentoId, codigoLimpo);

        if (produtoLocal.isPresent()) {
            Produto p = produtoLocal.get();
            return ProdutoCatalogoResponseDTO.deEntidade(p, "LOJA");
        }

        // 2. Fallback: catálogo aberto externo (Open Food Facts)
        return catalogoExternoService.buscarPorCodigoBarras(codigoLimpo)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Nenhum produto encontrado para o código de barras informado: " + codigoLimpo));
    }
}