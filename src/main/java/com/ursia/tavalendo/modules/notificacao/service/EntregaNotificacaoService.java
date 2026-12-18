package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.modules.notificacao.model.DispositivoPush;
import com.ursia.tavalendo.modules.notificacao.model.StatusEntrega;
import com.ursia.tavalendo.modules.notificacao.repository.DispositivoPushRepository;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.MensagemPush;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.ResultadoPush;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Entrega mensagens pelos canais (push Expo e Telegram), isolando os clientes HTTP
 * do restante da regra de negócio. Tokens de push recusados pelo Expo são removidos.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EntregaNotificacaoService {

    private final DispositivoPushRepository dispositivoPushRepository;
    private final ExpoPushClient expoPushClient;
    private final TelegramClient telegramClient;

    public boolean possuiDispositivos(Long usuarioId) {
        return !dispositivoPushRepository.findByUsuarioId(usuarioId).isEmpty();
    }

    /** Envia push para todos os dispositivos do usuário. Retorna true se ao menos um foi aceito. */
    public boolean enviarPush(Long usuarioId, String titulo, String corpo, Map<String, Object> dados) {
        List<DispositivoPush> dispositivos = dispositivoPushRepository.findByUsuarioId(usuarioId);
        if (dispositivos.isEmpty()) {
            return false;
        }
        List<MensagemPush> mensagens = dispositivos.stream()
                .map(d -> new MensagemPush(d.getTokenExpo(), titulo, corpo, dados))
                .toList();

        List<ResultadoPush> resultados = expoPushClient.enviar(mensagens);
        resultados.stream()
                .filter(ResultadoPush::dispositivoInvalido)
                .forEach(r -> {
                    dispositivoPushRepository.deleteByTokenExpo(r.token());
                    log.info("Dispositivo de push inválido removido (usuário {}).", usuarioId);
                });
        return resultados.stream().anyMatch(ResultadoPush::ok);
    }

    /**
     * Um push para um usuário. {@code chave} identifica o pedido no resultado (ex.: o id do
     * destinatário da notificação).
     */
    public record PedidoPush(Long chave, Long usuarioId, String titulo, String corpo, Map<String, Object> dados) {
    }

    /**
     * Envia vários pushes de uma vez (o Expo recebe em lotes de 100). Para cada pedido devolve
     * ENVIADO se algum aparelho do usuário aceitou, FALHOU se nenhum aceitou e INDISPONIVEL se o
     * usuário não tem aparelho registrado.
     */
    public Map<Long, StatusEntrega> enviarPushParaVarios(List<PedidoPush> pedidos) {
        Map<Long, StatusEntrega> status = new HashMap<>();
        if (pedidos.isEmpty()) {
            return status;
        }
        Map<Long, List<String>> tokensPorUsuario = dispositivoPushRepository
                .findByUsuarioIdIn(pedidos.stream().map(PedidoPush::usuarioId).distinct().toList()).stream()
                .collect(Collectors.groupingBy(d -> d.getUsuario().getId(),
                        Collectors.mapping(DispositivoPush::getTokenExpo, Collectors.toList())));

        List<MensagemPush> mensagens = new ArrayList<>();
        List<Long> chaves = new ArrayList<>();
        for (PedidoPush p : pedidos) {
            List<String> tokens = tokensPorUsuario.getOrDefault(p.usuarioId(), List.of());
            if (tokens.isEmpty()) {
                status.put(p.chave(), StatusEntrega.INDISPONIVEL);
                continue;
            }
            for (String token : tokens) {
                mensagens.add(new MensagemPush(token, p.titulo(), p.corpo(), p.dados()));
                chaves.add(p.chave());
            }
        }
        if (mensagens.isEmpty()) {
            return status;
        }

        List<ResultadoPush> resultados = expoPushClient.enviar(mensagens);
        for (int i = 0; i < chaves.size(); i++) {
            ResultadoPush r = i < resultados.size() ? resultados.get(i) : null;
            StatusEntrega s = r != null && r.ok() ? StatusEntrega.ENVIADO : StatusEntrega.FALHOU;
            status.merge(chaves.get(i), s,
                    (a, b) -> a == StatusEntrega.ENVIADO || b == StatusEntrega.ENVIADO ? StatusEntrega.ENVIADO : StatusEntrega.FALHOU);
            if (r != null && r.dispositivoInvalido()) {
                dispositivoPushRepository.deleteByTokenExpo(r.token());
                log.info("Dispositivo de push inválido removido.");
            }
        }
        return status;
    }

    public boolean enviarTelegram(Long chatId, String texto) {
        return chatId != null && telegramClient.enviarMensagem(chatId, texto);
    }
}
