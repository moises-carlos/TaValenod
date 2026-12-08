package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.notificacao.service.TelegramBotService;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient.Atualizacao;
import com.ursia.tavalendo.modules.notificacao.service.TelegramPollingJob;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TelegramPollingJobTest {

    private final TelegramClient cliente = mock(TelegramClient.class);
    private final TelegramBotService bot = mock(TelegramBotService.class);
    private final TelegramPollingJob job = new TelegramPollingJob(cliente, bot);

    @Test
    void deveResponderMensagensEAvancarOOffset() {
        when(cliente.habilitado()).thenReturn(true);
        when(cliente.buscarAtualizacoes(isNull())).thenReturn(List.of(
                new Atualizacao(10, 1L, "/start"),
                new Atualizacao(11, 0L, null)));
        when(bot.responder(1L, "/start")).thenReturn("oi");

        job.consultar();

        verify(cliente).enviarMensagem(1L, "oi");
        verify(cliente, never()).enviarMensagem(0L, null);

        // próxima consulta usa offset = último update_id + 1
        when(cliente.buscarAtualizacoes(12L)).thenReturn(List.of());
        job.consultar();
        verify(cliente).buscarAtualizacoes(12L);
    }

    @Test
    void semTokenNaoDeveConsultar() {
        when(cliente.habilitado()).thenReturn(false);

        job.consultar();

        verify(cliente, never()).buscarAtualizacoes(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void falhaEmUmaMensagemNaoDeveImpedirAsSeguintes() {
        when(cliente.habilitado()).thenReturn(true);
        when(cliente.buscarAtualizacoes(isNull())).thenReturn(List.of(
                new Atualizacao(1, 1L, "a"), new Atualizacao(2, 2L, "b")));
        when(bot.responder(1L, "a")).thenThrow(new IllegalStateException("boom"));
        when(bot.responder(2L, "b")).thenReturn("ok");

        job.consultar();

        verify(cliente).enviarMensagem(2L, "ok");
    }
}
