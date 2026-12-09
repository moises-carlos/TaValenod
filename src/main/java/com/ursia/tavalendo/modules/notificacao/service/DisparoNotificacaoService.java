package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.admin.model.AlvoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.model.TipoAcaoAdmin;
import com.ursia.tavalendo.modules.admin.service.AcaoAdminService;
import com.ursia.tavalendo.modules.admin.service.AdminLojaService;
import com.ursia.tavalendo.modules.notificacao.dto.EnviarNotificacaoRequestDTO;
import com.ursia.tavalendo.modules.notificacao.dto.EnvioNotificacaoResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.NotificacaoAdminResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.PreviaEnvioResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.PreviaNotificacaoDTO;
import com.ursia.tavalendo.modules.notificacao.dto.ResumoEntregaDTO;
import com.ursia.tavalendo.modules.notificacao.model.CategoriaNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.Notificacao;
import com.ursia.tavalendo.modules.notificacao.model.NotificacaoDestinatario;
import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.StatusEntrega;
import com.ursia.tavalendo.modules.notificacao.model.TipoNotificacao;
import com.ursia.tavalendo.modules.notificacao.repository.NotificacaoDestinatarioRepository;
import com.ursia.tavalendo.modules.notificacao.repository.NotificacaoRepository;
import com.ursia.tavalendo.modules.notificacao.repository.PreferenciaNotificacaoRepository;
import com.ursia.tavalendo.modules.notificacao.service.EntregaNotificacaoService.PedidoPush;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.service.ProdutoService;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Notificações que o ADMIN manda às lojas. A categoria decide quem da loja recebe
 * ({@link CategoriaNotificacao}); cada destinatário ganha a notificação na caixa de entrada do app
 * e, conforme as preferências dele, por push e Telegram.
 *
 * <p>O envio grava tudo numa transação, entrega pelos canais fora dela (chamadas HTTP não seguram
 * o banco) e depois grava o resultado de cada entrega.
 */
@Service
public class DisparoNotificacaoService {

    private static final int LIMITE_CORPO_PUSH = 180;

    private final AdminLojaService adminLojaService;
    private final ProdutoService produtoService;
    private final ResumoDiarioService resumoDiarioService;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final NotificacaoDestinatarioRepository destinatarioRepository;
    private final PreferenciaNotificacaoRepository preferenciaRepository;
    private final EntregaNotificacaoService entregaService;
    private final AcaoAdminService acaoAdminService;
    private final UsuarioAutenticado usuarioAutenticado;
    private final Clock clock;
    private final TransactionTemplate transacao;

    public DisparoNotificacaoService(
            AdminLojaService adminLojaService,
            ProdutoService produtoService,
            ResumoDiarioService resumoDiarioService,
            UsuarioRepository usuarioRepository,
            NotificacaoRepository notificacaoRepository,
            NotificacaoDestinatarioRepository destinatarioRepository,
            PreferenciaNotificacaoRepository preferenciaRepository,
            EntregaNotificacaoService entregaService,
            AcaoAdminService acaoAdminService,
            UsuarioAutenticado usuarioAutenticado,
            Clock clock,
            PlatformTransactionManager transactionManager
    ) {
        this.adminLojaService = adminLojaService;
        this.produtoService = produtoService;
        this.resumoDiarioService = resumoDiarioService;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoRepository = notificacaoRepository;
        this.destinatarioRepository = destinatarioRepository;
        this.preferenciaRepository = preferenciaRepository;
        this.entregaService = entregaService;
        this.acaoAdminService = acaoAdminService;
        this.usuarioAutenticado = usuarioAutenticado;
        this.clock = clock;
        this.transacao = new TransactionTemplate(transactionManager);
    }

    /** O que vai para uma loja; {@code motivoIgnorada} preenchido quando ela fica de fora. */
    private record Plano(Estabelecimento loja, String titulo, String mensagem, String corpoPush,
                         Set<Long> produtoIds, List<Usuario> destinatarios, String motivoIgnorada) {

        static Plano ignorada(Estabelecimento loja, String motivo) {
            return new Plano(loja, null, null, null, Set.of(), List.of(), motivo);
        }

        boolean enviavel() {
            return motivoIgnorada == null;
        }

        PreviaNotificacaoDTO previa() {
            return new PreviaNotificacaoDTO(loja.getId(), loja.getNome(), destinatarios.size(),
                    titulo, mensagem, motivoIgnorada);
        }
    }

    /** Uma entrega a fazer depois de gravar. */
    private record Entrega(Long destinatarioId, Long usuarioId, Long notificacaoId, CategoriaNotificacao categoria,
                           String titulo, String corpoPush, String textoTelegram) {
    }

    @Transactional(readOnly = true)
    public PreviaEnvioResponseDTO previa(EnviarNotificacaoRequestDTO dto) {
        CategoriaNotificacao categoria = validar(dto);
        List<Plano> planos = planejar(dto, categoria);
        return new PreviaEnvioResponseDTO(categoria,
                planos.stream().mapToInt(p -> p.destinatarios().size()).sum(),
                planos.stream().map(Plano::previa).toList());
    }

    public EnvioNotificacaoResponseDTO enviar(EnviarNotificacaoRequestDTO dto) {
        CategoriaNotificacao categoria = validar(dto);
        return executarEnvio(categoria, dto.tipo(), () -> planejar(dto, categoria), true);
    }

    /** Remetente gravado nos avisos automáticos (lembretes de cobrança). */
    public static final String REMETENTE_SISTEMA = "Sistema (aviso automático)";

    /**
     * Aviso automático do sistema para os destinatários da categoria numa loja (ex.: lembrete de
     * cobrança para o GERENTE). Vai para a caixa de entrada e pelos canais como os envios do ADMIN,
     * mas sem autor e sem entrar no log de ações. Retorna quantas pessoas receberam.
     */
    public int enviarAvisoDoSistema(Long estabelecimentoId, CategoriaNotificacao categoria, String titulo,
                                    String mensagem) {
        EnvioNotificacaoResponseDTO r = executarEnvio(categoria, TipoNotificacao.MENSAGEM, () -> {
            Estabelecimento loja = adminLojaService.exigirLoja(estabelecimentoId);
            List<Usuario> destinatarios = usuarioRepository
                    .findByEstabelecimentoIdAndAtivoTrueOrderByNomeAsc(estabelecimentoId)
                    .stream().filter(u -> categoria.alcanca(u.getRole())).toList();
            return List.of(destinatarios.isEmpty()
                    ? Plano.ignorada(loja, "A loja não tem destinatários ativos.")
                    : new Plano(loja, titulo, mensagem, cortar(mensagem), Set.of(), destinatarios, null));
        }, false);
        return r.enviadas().stream().mapToInt(n -> (int) n.destinatarios()).sum();
    }

    /**
     * Grava as notificações numa transação, entrega fora dela e grava o resultado. Com
     * {@code envioDoAdmin}, o autor é o ADMIN logado e cada notificação vai para o log de ações.
     */
    private EnvioNotificacaoResponseDTO executarEnvio(CategoriaNotificacao categoria, TipoNotificacao tipo,
                                                      Supplier<List<Plano>> planejamento, boolean envioDoAdmin) {
        String lote = UUID.randomUUID().toString();
        List<PreviaNotificacaoDTO> ignoradas = new ArrayList<>();
        List<Long> notificacaoIds = new ArrayList<>();

        List<Entrega> entregas = transacao.execute(status -> {
            Usuario autor = envioDoAdmin ? usuarioAutenticado.get() : null;
            LocalDateTime agora = LocalDateTime.now(clock);
            List<Entrega> lista = new ArrayList<>();
            for (Plano plano : planejamento.get()) {
                if (!plano.enviavel()) {
                    ignoradas.add(plano.previa());
                    continue;
                }
                Notificacao notificacao = notificacaoRepository.save(Notificacao.builder()
                        .estabelecimento(plano.loja()).lote(lote).categoria(categoria).tipo(tipo)
                        .titulo(plano.titulo()).mensagem(plano.mensagem())
                        .produtoIds(new LinkedHashSet<>(plano.produtoIds()))
                        .enviadoPorId(autor != null ? autor.getId() : null)
                        .enviadoPorEmail(autor != null ? autor.getEmail() : REMETENTE_SISTEMA).criadoEm(agora)
                        .build());
                notificacaoIds.add(notificacao.getId());
                String textoTelegram = "TaValendo - " + plano.loja().getNome() + "\n" + plano.titulo()
                        + "\n\n" + plano.mensagem();
                for (Usuario usuario : plano.destinatarios()) {
                    NotificacaoDestinatario d = destinatarioRepository.save(NotificacaoDestinatario.builder()
                            .notificacao(notificacao).usuario(usuario).build());
                    lista.add(new Entrega(d.getId(), usuario.getId(), notificacao.getId(), categoria,
                            plano.titulo(), plano.corpoPush(), textoTelegram));
                }
                if (envioDoAdmin) {
                    acaoAdminService.registrar(TipoAcaoAdmin.NOTIFICACAO_ENVIADA, AlvoAcaoAdmin.NOTIFICACAO,
                            notificacao.getId(), plano.loja().getId(),
                            "Categoria: " + categoria + "; tipo: " + tipo + "; título: " + plano.titulo()
                                    + "; destinatários: " + plano.destinatarios().size());
                }
            }
            return lista;
        });

        Map<Long, StatusEntrega[]> resultados = entregar(entregas == null ? List.of() : entregas);

        transacao.executeWithoutResult(status -> resultados.forEach((destinatarioId, s) ->
                destinatarioRepository.findById(destinatarioId).ifPresent(d -> {
                    d.setStatusPush(s[0]);
                    d.setStatusTelegram(s[1]);
                })));

        List<NotificacaoAdminResponseDTO> enviadas = transacao.execute(status -> {
            List<Notificacao> salvas = notificacaoRepository.findAllById(notificacaoIds);
            return montarRespostas(salvas);
        });
        return new EnvioNotificacaoResponseDTO(lote, enviadas, ignoradas);
    }

    /** Histórico de envios, mais recentes primeiro, com leitura e entrega de cada notificação. */
    @Transactional(readOnly = true)
    public Page<NotificacaoAdminResponseDTO> buscar(Long estabelecimentoId, CategoriaNotificacao categoria,
                                                    Pageable pageable) {
        Specification<Notificacao> filtro = (root, query, cb) -> cb.conjunction();
        if (estabelecimentoId != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("estabelecimento").get("id"), estabelecimentoId));
        }
        if (categoria != null) {
            filtro = filtro.and((root, query, cb) -> cb.equal(root.get("categoria"), categoria));
        }
        Page<Notificacao> pagina = notificacaoRepository.findAll(filtro, pageable);
        Map<Long, NotificacaoAdminResponseDTO> porId = montarRespostas(pagina.getContent()).stream()
                .collect(Collectors.toMap(NotificacaoAdminResponseDTO::id, Function.identity()));
        return pagina.map(n -> porId.get(n.getId()));
    }

    private List<NotificacaoAdminResponseDTO> montarRespostas(List<Notificacao> notificacoes) {
        if (notificacoes.isEmpty()) {
            return List.of();
        }
        Map<Long, ResumoEntregaDTO> resumos = destinatarioRepository
                .resumirEntregas(notificacoes.stream().map(Notificacao::getId).toList()).stream()
                .collect(Collectors.toMap(ResumoEntregaDTO::notificacaoId, Function.identity()));
        return notificacoes.stream()
                .map(n -> NotificacaoAdminResponseDTO.de(n, resumos.getOrDefault(n.getId(), ResumoEntregaDTO.vazio(n.getId()))))
                .toList();
    }

    /** Confere a combinação de tipo e categoria e devolve a categoria efetiva. */
    private CategoriaNotificacao validar(EnviarNotificacaoRequestDTO dto) {
        if (dto.tipo() == TipoNotificacao.MENSAGEM) {
            if (dto.categoria() == null) {
                throw new RegraNegocioException("Escolha a categoria da mensagem.");
            }
            if (vazio(dto.titulo()) || vazio(dto.mensagem())) {
                throw new RegraNegocioException("Informe o título e a mensagem.");
            }
            return dto.categoria();
        }
        if (dto.categoria() != null && dto.categoria() != CategoriaNotificacao.PRODUTO) {
            throw new RegraNegocioException("Resumo de validade e aviso de produtos são da categoria PRODUTO.");
        }
        if (dto.tipo() == TipoNotificacao.PRODUTOS) {
            if (dto.estabelecimentoIds().stream().distinct().count() != 1) {
                throw new RegraNegocioException("O aviso de produtos vai para uma loja por vez.");
            }
            if (dto.produtoIds() == null || dto.produtoIds().isEmpty()) {
                throw new RegraNegocioException("Escolha ao menos um produto.");
            }
        }
        return CategoriaNotificacao.PRODUTO;
    }

    private List<Plano> planejar(EnviarNotificacaoRequestDTO dto, CategoriaNotificacao categoria) {
        LocalDate hoje = LocalDate.now(clock);
        String recado = vazio(dto.mensagem()) ? null : dto.mensagem().trim();
        String tituloInformado = vazio(dto.titulo()) ? null : dto.titulo().trim();

        List<Plano> planos = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(dto.estabelecimentoIds())) {
            Estabelecimento loja = adminLojaService.exigirLoja(id);
            List<Usuario> destinatarios = usuarioRepository.findByEstabelecimentoIdAndAtivoTrueOrderByNomeAsc(id)
                    .stream().filter(u -> categoria.alcanca(u.getRole())).toList();
            if (destinatarios.isEmpty()) {
                planos.add(Plano.ignorada(loja, categoria == CategoriaNotificacao.ASSINATURA
                        ? "A loja não tem gerente ativo." : "A loja não tem usuários ativos."));
                continue;
            }

            switch (dto.tipo()) {
                case MENSAGEM -> planos.add(new Plano(loja, tituloInformado, recado, cortar(recado),
                        Set.of(), destinatarios, null));
                case RESUMO_VALIDADE -> planos.add(resumoDiarioService
                        .montar(loja, !Boolean.FALSE.equals(dto.incluirAtencao()), hoje)
                        .map(r -> new Plano(loja,
                                tituloInformado != null ? tituloInformado : r.tituloPush(),
                                recado != null ? recado + "\n\n" + r.texto() : r.texto(),
                                recado != null ? cortar(recado) : r.corpoPush(),
                                Set.of(), destinatarios, null))
                        .orElseGet(() -> Plano.ignorada(loja, "Nenhum produto em atenção, crítico ou vencido agora.")));
                case PRODUTOS -> planos.add(planoProdutos(loja, dto.produtoIds(), tituloInformado, recado,
                        destinatarios, hoje));
            }
        }
        return planos;
    }

    private Plano planoProdutos(Estabelecimento loja, List<Long> ids, String titulo, String recado,
                                List<Usuario> destinatarios, LocalDate hoje) {
        List<Produto> produtos = new LinkedHashSet<>(ids).stream()
                .map(id -> produtoService.buscarProdutoAtivo(loja.getId(), id))
                .sorted(Comparator.comparing(Produto::getDataValidade))
                .toList();

        StringBuilder texto = new StringBuilder();
        if (recado != null) {
            texto.append(recado).append("\n\n");
        }
        texto.append("Produtos:");
        for (Produto p : produtos) {
            texto.append("\n• ").append(p.getNome()).append(" (").append(p.getQuantidade()).append(" un) - ")
                    .append(ResumoDiarioService.descreverPrazo(ChronoUnit.DAYS.between(hoje, p.getDataValidade())));
        }
        String tituloFinal = titulo != null ? titulo
                : produtos.size() == 1 ? "1 produto precisa de atenção" : produtos.size() + " produtos precisam de atenção";
        String corpo = recado != null ? cortar(recado)
                : cortar(produtos.stream().map(Produto::getNome).collect(Collectors.joining(", ")));
        Set<Long> produtoIds = produtos.stream().map(Produto::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        return new Plano(loja, tituloFinal, texto.toString(), corpo, produtoIds, destinatarios, null);
    }

    /**
     * Entrega por push (todos de uma vez) e Telegram, respeitando as preferências de cada usuário.
     * Devolve, por destinatário, {status do push, status do Telegram}.
     */
    private Map<Long, StatusEntrega[]> entregar(List<Entrega> entregas) {
        Map<Long, StatusEntrega[]> resultado = new HashMap<>();
        if (entregas.isEmpty()) {
            return resultado;
        }
        Map<Long, PreferenciaNotificacao> preferencias = preferenciaRepository
                .findByUsuarioIdIn(entregas.stream().map(Entrega::usuarioId).distinct().toList()).stream()
                .collect(Collectors.toMap(p -> p.getUsuario().getId(), Function.identity()));

        List<PedidoPush> pedidos = new ArrayList<>();
        for (Entrega e : entregas) {
            PreferenciaNotificacao p = preferencias.get(e.usuarioId());
            // Sem preferência gravada vale o padrão: push ligado, Telegram desligado.
            boolean push = p == null || p.isCanalPush();
            resultado.put(e.destinatarioId(), new StatusEntrega[]{StatusEntrega.INDISPONIVEL, StatusEntrega.INDISPONIVEL});
            if (push) {
                pedidos.add(new PedidoPush(e.destinatarioId(), e.usuarioId(), e.titulo(), e.corpoPush(),
                        Map.of("tipo", "notificacao", "notificacaoId", e.notificacaoId(),
                                "categoria", e.categoria().name())));
            }
        }
        entregaService.enviarPushParaVarios(pedidos).forEach((chave, s) -> resultado.get(chave)[0] = s);

        for (Entrega e : entregas) {
            PreferenciaNotificacao p = preferencias.get(e.usuarioId());
            if (p != null && p.isCanalTelegram() && p.telegramVinculado()) {
                boolean ok = entregaService.enviarTelegram(p.getTelegramChatId(), e.textoTelegram());
                resultado.get(e.destinatarioId())[1] = ok ? StatusEntrega.ENVIADO : StatusEntrega.FALHOU;
            }
        }
        return resultado;
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }

    private static String cortar(String texto) {
        if (texto == null) return "";
        String linha = texto.replaceAll("\\s+", " ").trim();
        return linha.length() <= LIMITE_CORPO_PUSH ? linha : linha.substring(0, LIMITE_CORPO_PUSH - 1) + "…";
    }
}
