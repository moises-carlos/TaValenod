package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.modules.notificacao.model.DispositivoPush;
import com.ursia.tavalendo.modules.notificacao.repository.DispositivoPushRepository;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.MensagemPush;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.ResultadoPush;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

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

    public boolean enviarTelegram(Long chatId, String texto) {
        return chatId != null && telegramClient.enviarMensagem(chatId, texto);
    }
}
