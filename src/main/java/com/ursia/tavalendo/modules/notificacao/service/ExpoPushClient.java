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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cliente da API de push do Expo ({@code exp.host/--/api/v2/push/send}).
 * Envia em lotes de até 100 mensagens e informa quais tokens o Expo recusou por
 * {@code DeviceNotRegistered}, para que sejam removidos do cadastro.
 */
@Slf4j
@Component
public class ExpoPushClient {

    public record MensagemPush(String token, String titulo, String corpo, Map<String, Object> dados) {
    }

    /**
     * @param dispositivoInvalido true quando o Expo informa que o token não é mais válido
     */
    public record ResultadoPush(String token, boolean ok, boolean dispositivoInvalido) {
    }

    private static final int TAMANHO_LOTE = 100;
    private static final int TENTATIVAS = 2;
    private static final long ESPERA_ENTRE_TENTATIVAS_MS = 500;

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String url;
    private final String tokenAcesso;

    public ExpoPushClient(
            @Value("${expo.push.url:https://exp.host/--/api/v2/push/send}") String url,
            @Value("${expo.push.access-token:}") String tokenAcesso
    ) {
        this.url = url;
        this.tokenAcesso = tokenAcesso == null ? "" : tokenAcesso.trim();
    }

    public List<ResultadoPush> enviar(List<MensagemPush> mensagens) {
        List<ResultadoPush> resultados = new ArrayList<>();
        for (int i = 0; i < mensagens.size(); i += TAMANHO_LOTE) {
            List<MensagemPush> lote = mensagens.subList(i, Math.min(i + TAMANHO_LOTE, mensagens.size()));
            resultados.addAll(enviarLote(lote));
        }
        return resultados;
    }

    private List<ResultadoPush> enviarLote(List<MensagemPush> lote) {
        List<ResultadoPush> falhaTotal = lote.stream()
                .map(m -> new ResultadoPush(m.token(), false, false)).toList();
        try {
            List<Map<String, Object>> corpo = new ArrayList<>();
            for (MensagemPush m : lote) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("to", m.token());
                item.put("title", m.titulo());
                item.put("body", m.corpo());
                item.put("sound", "default");
                item.put("data", m.dados());
                corpo.add(item);
            }
            HttpRequest.Builder request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(8))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(corpo)));
            if (!tokenAcesso.isEmpty()) {
                request.header("Authorization", "Bearer " + tokenAcesso);
            }

            HttpResponse<String> resposta = executar(request.build());
            if (resposta == null || resposta.statusCode() != 200) {
                log.warn("Expo Push respondeu com falha (status {}).", resposta == null ? "sem resposta" : resposta.statusCode());
                return falhaTotal;
            }

            JsonNode dados = objectMapper.readTree(resposta.body()).path("data");
            if (!dados.isArray() || dados.size() != lote.size()) {
                log.warn("Resposta inesperada do Expo Push.");
                return falhaTotal;
            }
            List<ResultadoPush> resultados = new ArrayList<>();
            for (int i = 0; i < lote.size(); i++) {
                JsonNode item = dados.get(i);
                boolean ok = "ok".equals(item.path("status").asText());
                boolean invalido = "DeviceNotRegistered".equals(item.path("details").path("error").asText());
                resultados.add(new ResultadoPush(lote.get(i).token(), ok, invalido));
            }
            return resultados;
        } catch (Exception e) {
            log.warn("Falha ao enviar push pelo Expo: {}", e.getClass().getSimpleName());
            return falhaTotal;
        }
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
                log.warn("Erro de rede ao falar com o Expo (tentativa {}): {}", tentativa, e.getClass().getSimpleName());
            }
            if (tentativa < TENTATIVAS) {
                Thread.sleep(ESPERA_ENTRE_TENTATIVAS_MS);
            }
        }
        return ultima;
    }
}
