package com.ursia.tavalendo.modules.notificacao.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cliente mínimo da Bot API do Telegram (envio de mensagens e leitura de atualizações por polling).
 * O token do bot compõe a URL das chamadas, por isso NUNCA é logado e as falhas registram
 * apenas o tipo da exceção. Cada chamada tem timeout e uma nova tentativa em caso de erro transitório.
 */
@Slf4j
@Component
public class TelegramClient {

    /** Mensagem de texto recebida pelo bot. */
    public record Atualizacao(long updateId, long chatId, String texto) {
    }

    private static final int LIMITE_TEXTO_TELEGRAM = 4096;
    private static final int TENTATIVAS = 2;
    private static final long ESPERA_ENTRE_TENTATIVAS_MS = 500;

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String baseUrl;
    private final String token;

    public TelegramClient(
            @Value("${telegram.api.base-url:https://api.telegram.org}") String baseUrl,
            @Value("${telegram.bot.token:}") String token
    ) {
        this.baseUrl = baseUrl;
        this.token = token == null ? "" : token.trim();
    }

    /** Indica se há token configurado; sem ele nenhuma chamada é feita. */
    public boolean habilitado() {
        return !token.isEmpty();
    }

    public boolean enviarMensagem(long chatId, String texto) {
        if (!habilitado()) {
            return false;
        }
        try {
            String corpo = objectMapper.writeValueAsString(Map.of(
                    "chat_id", chatId,
                    "text", texto.length() > LIMITE_TEXTO_TELEGRAM ? texto.substring(0, LIMITE_TEXTO_TELEGRAM) : texto));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/bot" + token + "/sendMessage"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(corpo))
                    .build();
            HttpResponse<String> resposta = executar(request);
            return resposta != null && resposta.statusCode() == 200;
        } catch (Exception e) {
            log.warn("Falha ao enviar mensagem ao Telegram: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * Busca mensagens novas (sem espera longa). {@code offset} deve ser o último update_id processado + 1.
     */
    public List<Atualizacao> buscarAtualizacoes(Long offset) {
        List<Atualizacao> atualizacoes = new ArrayList<>();
        if (!habilitado()) {
            return atualizacoes;
        }
        try {
            String url = baseUrl + "/bot" + token + "/getUpdates?timeout=0&limit=50"
                    + (offset != null ? "&offset=" + offset : "");
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> resposta = executar(request);
            if (resposta == null || resposta.statusCode() != 200) {
                return atualizacoes;
            }
            for (JsonNode item : objectMapper.readTree(resposta.body()).path("result")) {
                long updateId = item.path("update_id").asLong();
                JsonNode mensagem = item.path("message");
                String texto = mensagem.path("text").asText(null);
                if (mensagem.path("chat").has("id")) {
                    atualizacoes.add(new Atualizacao(updateId, mensagem.path("chat").path("id").asLong(), texto));
                } else {
                    // Atualização sem texto/chat: mantém o update_id para o offset avançar.
                    atualizacoes.add(new Atualizacao(updateId, 0, null));
                }
            }
        } catch (Exception e) {
            log.warn("Falha ao buscar atualizações do Telegram: {}", e.getClass().getSimpleName());
        }
        return atualizacoes;
    }

    private HttpResponse<String> executar(HttpRequest request) throws InterruptedException {
        HttpResponse<String> ultima = null;
        for (int tentativa = 1; tentativa <= TENTATIVAS; tentativa++) {
            try {
                ultima = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (ultima.statusCode() < 500) {
                    return ultima;
                }
            } catch (IOException e) {
                log.warn("Erro de rede ao falar com o Telegram (tentativa {}): {}", tentativa, e.getClass().getSimpleName());
            }
            if (tentativa < TENTATIVAS) {
                Thread.sleep(ESPERA_ENTRE_TENTATIVAS_MS);
            }
        }
        return ultima;
    }
}
