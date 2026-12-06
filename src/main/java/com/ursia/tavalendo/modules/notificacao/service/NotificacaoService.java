package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.notificacao.dto.AtualizarPreferenciaRequestDTO;
import com.ursia.tavalendo.modules.notificacao.dto.PreferenciaNotificacaoResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.RegistrarDispositivoRequestDTO;
import com.ursia.tavalendo.modules.notificacao.dto.TesteNotificacaoResponseDTO;
import com.ursia.tavalendo.modules.notificacao.dto.VinculoTelegramResponseDTO;
import com.ursia.tavalendo.modules.notificacao.model.CanalNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.CodigoVinculoTelegram;
import com.ursia.tavalendo.modules.notificacao.model.DispositivoPush;
import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;
import com.ursia.tavalendo.modules.notificacao.repository.CodigoVinculoTelegramRepository;
import com.ursia.tavalendo.modules.notificacao.repository.DispositivoPushRepository;
import com.ursia.tavalendo.modules.notificacao.repository.PreferenciaNotificacaoRepository;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Gerencia dispositivos, preferências e o vínculo com o Telegram do usuário autenticado.
 * Os métodos {@code vincularTelegram} e {@code desvincularPorChat} são chamados pelo bot,
 * a partir do chat, e não usam o usuário logado.
 */
@Service
@RequiredArgsConstructor
public class NotificacaoService {

    private static final String ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int TAMANHO_CODIGO = 8;
    private static final int VALIDADE_CODIGO_MINUTOS = 10;

    private final UsuarioAutenticado usuarioAutenticado;
    private final DispositivoPushRepository dispositivoPushRepository;
    private final PreferenciaNotificacaoRepository preferenciaRepository;
    private final CodigoVinculoTelegramRepository codigoVinculoRepository;
    private final EntregaNotificacaoService entregaService;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Value("${telegram.bot.username:}")
    private String botUsername;

    @Transactional
    public void registrarDispositivo(RegistrarDispositivoRequestDTO dto) {
        Usuario usuario = usuarioAutenticado.get();
        DispositivoPush dispositivo = dispositivoPushRepository.findByTokenExpo(dto.tokenExpo())
                .orElseGet(() -> DispositivoPush.builder()
                        .tokenExpo(dto.tokenExpo())
                        .criadoEm(LocalDateTime.now(clock))
                        .build());
        // O mesmo aparelho pode trocar de conta: o token passa a pertencer ao usuário atual.
        dispositivo.setUsuario(usuario);
        dispositivo.setPlataforma(dto.plataforma());
        dispositivoPushRepository.save(dispositivo);
        obterOuCriarPreferencia(usuario);
    }

    @Transactional
    public void removerDispositivo(String tokenExpo) {
        dispositivoPushRepository.deleteByTokenExpoAndUsuarioId(tokenExpo, usuarioAutenticado.get().getId());
    }

    @Transactional
    public PreferenciaNotificacaoResponseDTO obterPreferencias() {
        Usuario usuario = usuarioAutenticado.get();
        return paraDto(obterOuCriarPreferencia(usuario), usuario);
    }

    @Transactional
    public PreferenciaNotificacaoResponseDTO atualizarPreferencias(AtualizarPreferenciaRequestDTO dto) {
        Usuario usuario = usuarioAutenticado.get();
        PreferenciaNotificacao preferencia = obterOuCriarPreferencia(usuario);
        if (dto.canalTelegram() && !preferencia.telegramVinculado()) {
            throw new RegraNegocioException("Vincule o Telegram antes de ativar esse canal.");
        }
        preferencia.setCanalPush(dto.canalPush());
        preferencia.setCanalTelegram(dto.canalTelegram());
        preferencia.setIncluirAtencao(dto.incluirAtencao());
        preferencia.setHorarioEnvio(dto.horarioEnvio().withSecond(0).withNano(0));
        preferencia.setAtualizadoEm(LocalDateTime.now(clock));
        return paraDto(preferenciaRepository.save(preferencia), usuario);
    }

    @Transactional
    public VinculoTelegramResponseDTO gerarCodigoVinculo() {
        Usuario usuario = usuarioAutenticado.get();
        codigoVinculoRepository.deleteByUsuarioId(usuario.getId());
        codigoVinculoRepository.deleteByExpiraEmBefore(LocalDateTime.now(clock));

        String codigo;
        do {
            codigo = gerarCodigo();
        } while (codigoVinculoRepository.existsByCodigo(codigo));

        LocalDateTime expiraEm = LocalDateTime.now(clock).plusMinutes(VALIDADE_CODIGO_MINUTOS);
        codigoVinculoRepository.save(CodigoVinculoTelegram.builder()
                .usuario(usuario).codigo(codigo).expiraEm(expiraEm).usado(false).build());

        String bot = botUsername == null || botUsername.isBlank() ? "o bot do TaValendo" : "@" + botUsername;
        return new VinculoTelegramResponseDTO(
                codigo, expiraEm, botUsername == null || botUsername.isBlank() ? null : botUsername,
                "Abra o Telegram, procure " + bot + " e envie: /vincular " + codigo
                        + " (válido por " + VALIDADE_CODIGO_MINUTOS + " minutos).");
    }

    @Transactional
    public void desvincularTelegram() {
        Usuario usuario = usuarioAutenticado.get();
        preferenciaRepository.findByUsuarioId(usuario.getId()).ifPresent(this::limparTelegram);
    }

    /** Chamado pelo bot: associa o chat ao usuário dono do código. Retorna o nome do usuário se válido. */
    @Transactional
    public Optional<String> vincularTelegram(long chatId, String codigoInformado) {
        String codigo = codigoInformado == null ? "" : codigoInformado.replace("-", "").trim().toUpperCase();
        Optional<CodigoVinculoTelegram> encontrado = codigoVinculoRepository.findByCodigoAndUsadoFalse(codigo)
                .filter(c -> c.getExpiraEm().isAfter(LocalDateTime.now(clock)));
        if (encontrado.isEmpty()) {
            return Optional.empty();
        }

        CodigoVinculoTelegram vinculo = encontrado.get();
        Usuario usuario = vinculo.getUsuario();

        // Um chat pertence a uma única conta: desfaz o vínculo anterior, se houver.
        preferenciaRepository.findByTelegramChatId(chatId)
                .filter(p -> !p.getUsuario().getId().equals(usuario.getId()))
                .ifPresent(anterior -> {
                    limparTelegram(anterior);
                    preferenciaRepository.flush();
                });

        PreferenciaNotificacao preferencia = obterOuCriarPreferencia(usuario);
        preferencia.setTelegramChatId(chatId);
        preferencia.setCanalTelegram(true);
        preferencia.setAtualizadoEm(LocalDateTime.now(clock));
        preferenciaRepository.save(preferencia);

        vinculo.setUsado(true);
        codigoVinculoRepository.save(vinculo);
        return Optional.of(usuario.getNome());
    }

    /** Chamado pelo bot ({@code /desvincular}). Retorna true se havia vínculo. */
    @Transactional
    public boolean desvincularPorChat(long chatId) {
        Optional<PreferenciaNotificacao> preferencia = preferenciaRepository.findByTelegramChatId(chatId);
        preferencia.ifPresent(this::limparTelegram);
        return preferencia.isPresent();
    }

    /** Envia uma mensagem de teste pelos canais ativos e disponíveis do usuário. */
    public TesteNotificacaoResponseDTO enviarTeste() {
        Usuario usuario = usuarioAutenticado.get();
        PreferenciaNotificacao preferencia = preferenciaRepository.findByUsuarioId(usuario.getId())
                .orElseGet(() -> PreferenciaNotificacao.builder().usuario(usuario).build());

        List<CanalNotificacao> enviados = new ArrayList<>();
        List<CanalNotificacao> falhas = new ArrayList<>();

        if (preferencia.isCanalPush()) {
            boolean ok = entregaService.enviarPush(usuario.getId(), "TaValendo",
                    "Teste de notificação: tudo certo por aqui.", Map.of("tipo", "teste"));
            (ok ? enviados : falhas).add(CanalNotificacao.PUSH);
        }
        if (preferencia.isCanalTelegram() && preferencia.telegramVinculado()) {
            boolean ok = entregaService.enviarTelegram(preferencia.getTelegramChatId(),
                    "TaValendo: teste de notificação. Tudo certo por aqui!");
            (ok ? enviados : falhas).add(CanalNotificacao.TELEGRAM);
        }
        return new TesteNotificacaoResponseDTO(enviados, falhas);
    }

    private void limparTelegram(PreferenciaNotificacao preferencia) {
        preferencia.setTelegramChatId(null);
        preferencia.setCanalTelegram(false);
        preferencia.setAtualizadoEm(LocalDateTime.now(clock));
        preferenciaRepository.save(preferencia);
    }

    private PreferenciaNotificacao obterOuCriarPreferencia(Usuario usuario) {
        return preferenciaRepository.findByUsuarioId(usuario.getId())
                .orElseGet(() -> preferenciaRepository.save(PreferenciaNotificacao.builder()
                        .usuario(usuario)
                        .atualizadoEm(LocalDateTime.now(clock))
                        .build()));
    }

    private PreferenciaNotificacaoResponseDTO paraDto(PreferenciaNotificacao preferencia, Usuario usuario) {
        return PreferenciaNotificacaoResponseDTO.deEntidade(
                preferencia, dispositivoPushRepository.findByUsuarioId(usuario.getId()).size());
    }

    private String gerarCodigo() {
        StringBuilder sb = new StringBuilder(TAMANHO_CODIGO);
        for (int i = 0; i < TAMANHO_CODIGO; i++) {
            sb.append(ALFABETO_CODIGO.charAt(random.nextInt(ALFABETO_CODIGO.length())));
        }
        return sb.toString();
    }
}
