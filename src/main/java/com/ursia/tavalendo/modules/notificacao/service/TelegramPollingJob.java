package com.ursia.tavalendo.modules.notificacao.service;

import com.ursia.tavalendo.modules.notificacao.service.TelegramClient.Atualizacao;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Consulta periodicamente as mensagens novas do bot (polling) e responde aos comandos.
 * Não precisa de URL pública. Só atua se houver token configurado. O offset fica em memória:
 * após reiniciar, mensagens ainda não confirmadas no Telegram podem ser reprocessadas, o que é
 * inofensivo porque os comandos são idempotentes (um código usado simplesmente é recusado).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "tavalendo.telegram.polling.habilitado", havingValue = "true", matchIfMissing = true)
public class TelegramPollingJob {

    private final TelegramClient telegramClient;
    private final TelegramBotService botService;

    private Long proximoOffset;

    @Scheduled(fixedDelayString = "${tavalendo.telegram.polling.intervalo-ms:3000}")
    public void consultar() {
        if (!telegramClient.habilitado()) {
            return;
        }
        processar(telegramClient.buscarAtualizacoes(proximoOffset));
    }

    public void processar(List<Atualizacao> atualizacoes) {
        for (Atualizacao atualizacao : atualizacoes) {
            proximoOffset = atualizacao.updateId() + 1;
            if (atualizacao.chatId() == 0 || atualizacao.texto() == null) {
                continue;
            }
            try {
                String resposta = botService.responder(atualizacao.chatId(), atualizacao.texto());
                if (resposta != null) {
                    telegramClient.enviarMensagem(atualizacao.chatId(), resposta);
                }
            } catch (Exception e) {
                log.error("Falha ao processar mensagem do Telegram: {}", e.getClass().getSimpleName());
            }
        }
    }
}
