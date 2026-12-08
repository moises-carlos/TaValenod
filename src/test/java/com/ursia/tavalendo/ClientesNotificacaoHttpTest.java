package com.ursia.tavalendo;

import com.sun.net.httpserver.HttpServer;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.MensagemPush;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.ResultadoPush;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient.Atualizacao;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testa os clientes de Telegram e Expo contra um servidor HTTP local (sem rede externa).
 */
class ClientesNotificacaoHttpTest {

    private HttpServer servidor;
    private String base;

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.start();
        base = "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private void responder(String caminho, int status, String corpo, AtomicReference<String> recebido, AtomicInteger chamadas) {
        servidor.createContext(caminho, troca -> {
            chamadas.incrementAndGet();
            recebido.set(troca.getRequestURI() + " " + new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
    }

    @Test
    void telegramDeveEnviarMensagemComTokenNaUrlEJsonNoCorpo() {
        var recebido = new AtomicReference<String>();
        responder("/botSEGREDO/sendMessage", 200, "{\"ok\":true}", recebido, new AtomicInteger());

        boolean ok = new TelegramClient(base, "SEGREDO").enviarMensagem(42L, "Olá");

        assertThat(ok).isTrue();
        assertThat(recebido.get()).contains("/botSEGREDO/sendMessage").contains("\"chat_id\":42").contains("Olá");
    }

    @Test
    void telegramSemTokenNaoDeveFazerChamadas() {
        var chamadas = new AtomicInteger();
        responder("/", 200, "{}", new AtomicReference<>(), chamadas);

        TelegramClient cliente = new TelegramClient(base, "  ");

        assertThat(cliente.habilitado()).isFalse();
        assertThat(cliente.enviarMensagem(1L, "x")).isFalse();
        assertThat(cliente.buscarAtualizacoes(null)).isEmpty();
        assertThat(chamadas).hasValue(0);
    }

    @Test
    void telegramDeveTentarNovamenteEmErro5xxEDesistirDepois() {
        var chamadas = new AtomicInteger();
        responder("/botT/sendMessage", 502, "{}", new AtomicReference<>(), chamadas);

        boolean ok = new TelegramClient(base, "T").enviarMensagem(1L, "x");

        assertThat(ok).isFalse();
        assertThat(chamadas).hasValue(2);
    }

    @Test
    void telegramNaoDeveRepetirEmErro4xx() {
        var chamadas = new AtomicInteger();
        responder("/botT/sendMessage", 403, "{\"ok\":false}", new AtomicReference<>(), chamadas);

        assertThat(new TelegramClient(base, "T").enviarMensagem(1L, "x")).isFalse();
        assertThat(chamadas).hasValue(1);
    }

    @Test
    void telegramDeveLerAtualizacoesEEnviarOffset() {
        var recebido = new AtomicReference<String>();
        responder("/botT/getUpdates", 200, """
                {"ok":true,"result":[
                  {"update_id":10,"message":{"chat":{"id":99},"text":"/vincular ABC"}},
                  {"update_id":11,"message":{"chat":{"id":99}}},
                  {"update_id":12,"edited_channel_post":{}}
                ]}""", recebido, new AtomicInteger());

        List<Atualizacao> lista = new TelegramClient(base, "T").buscarAtualizacoes(10L);

        assertThat(recebido.get()).contains("offset=10");
        assertThat(lista).extracting(Atualizacao::updateId).containsExactly(10L, 11L, 12L);
        assertThat(lista.get(0).chatId()).isEqualTo(99L);
        assertThat(lista.get(0).texto()).isEqualTo("/vincular ABC");
        assertThat(lista.get(1).texto()).isNull();
        assertThat(lista.get(2).chatId()).isZero();
    }

    @Test
    void expoDeveInterpretarOkEDispositivoNaoRegistrado() {
        var recebido = new AtomicReference<String>();
        responder("/push", 200, """
                {"data":[{"status":"ok","id":"a"},
                         {"status":"error","message":"x","details":{"error":"DeviceNotRegistered"}},
                         {"status":"error","message":"y","details":{"error":"MessageRateExceeded"}}]}""",
                recebido, new AtomicInteger());

        List<ResultadoPush> r = new ExpoPushClient(base + "/push", "").enviar(List.of(
                new MensagemPush("ExponentPushToken[a]", "T", "C", Map.of("tipo", "x")),
                new MensagemPush("ExponentPushToken[b]", "T", "C", Map.of()),
                new MensagemPush("ExponentPushToken[c]", "T", "C", Map.of())));

        assertThat(r).extracting(ResultadoPush::ok).containsExactly(true, false, false);
        assertThat(r).extracting(ResultadoPush::dispositivoInvalido).containsExactly(false, true, false);
        assertThat(recebido.get()).contains("\"to\":\"ExponentPushToken[a]\"").contains("\"title\":\"T\"");
    }

    @Test
    void expoComFalhaDeRedeDeveMarcarTodosComoFalha() {
        // porta fechada
        List<ResultadoPush> r = new ExpoPushClient("http://127.0.0.1:1/push", "")
                .enviar(List.of(new MensagemPush("ExponentPushToken[a]", "T", "C", Map.of())));

        assertThat(r).hasSize(1);
        assertThat(r.get(0).ok()).isFalse();
        assertThat(r.get(0).dispositivoInvalido()).isFalse();
    }

    @Test
    void expoDeveEnviarEmLotesDe100() {
        var chamadas = new AtomicInteger();
        servidor.createContext("/push", troca -> {
            chamadas.incrementAndGet();
            int n = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).split("\"to\"", -1).length - 1;
            String corpo = "{\"data\":[" + "{\"status\":\"ok\"},".repeat(n).replaceAll(",$", "") + "]}";
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(200, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        List<MensagemPush> mensagens = new java.util.ArrayList<>();
        for (int i = 0; i < 250; i++) {
            mensagens.add(new MensagemPush("ExponentPushToken[t" + i + "]", "T", "C", Map.of()));
        }

        List<ResultadoPush> r = new ExpoPushClient(base + "/push", "").enviar(mensagens);

        assertThat(chamadas).hasValue(3);
        assertThat(r).hasSize(250).allMatch(ResultadoPush::ok);
    }
}
