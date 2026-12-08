package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.DispositivoPush;
import com.ursia.tavalendo.modules.notificacao.repository.DispositivoPushRepository;
import com.ursia.tavalendo.modules.notificacao.repository.PreferenciaNotificacaoRepository;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.MensagemPush;
import com.ursia.tavalendo.modules.notificacao.service.ExpoPushClient.ResultadoPush;
import com.ursia.tavalendo.modules.notificacao.repository.EnvioResumoRepository;
import com.ursia.tavalendo.modules.notificacao.service.EntregaNotificacaoService;
import com.ursia.tavalendo.modules.notificacao.service.ResumoDiarioJob;
import com.ursia.tavalendo.modules.notificacao.service.ResumoDiarioService;
import com.ursia.tavalendo.modules.notificacao.service.TelegramClient;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Resumo diário: horário, conteúdo, idempotência por dia/canal e isolamento entre lojas.
 */
@SpringBootTest
@AutoConfigureTestDatabase
@Transactional
class ResumoDiarioJobTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 6);
    private static final LocalDateTime AS_8H01 = DIA.atTime(8, 1);

    // O bean agendado fica desabilitado nos testes; o job é montado manualmente, sem agendamento.
    @Autowired private EnvioResumoRepository envioResumoRepository;
    @Autowired private ResumoDiarioService resumoDiarioService;
    @Autowired private EntregaNotificacaoService entregaService;
    @Autowired private Clock clock;
    private ResumoDiarioJob job;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private DispositivoPushRepository dispositivoRepository;
    @Autowired private PreferenciaNotificacaoRepository preferenciaRepository;

    @MockitoBean private ExpoPushClient expoPushClient;
    @MockitoBean private TelegramClient telegramClient;

    private Estabelecimento loja;
    private Usuario ana;

    @BeforeEach
    void preparar() {
        job = new ResumoDiarioJob(preferenciaRepository, envioResumoRepository, resumoDiarioService, entregaService, clock);
        loja = estabelecimentoRepository.save(Estabelecimento.builder().nome("Mercado Sol").cnpj("60000000000001").build());
        ana = usuarioRepository.save(Usuario.builder().nome("Ana").email("ana.job@teste.com")
                .senha("x").role(Role.GERENTE).estabelecimento(loja).build());
        when(expoPushClient.enviar(anyList())).thenAnswer(inv -> {
            List<MensagemPush> ms = inv.getArgument(0);
            return ms.stream().map(m -> new ResultadoPush(m.token(), true, false)).toList();
        });
        when(telegramClient.enviarMensagem(anyLong(), anyString())).thenReturn(true);
    }

    private Produto produto(Estabelecimento l, String nome, int qtd, SituacaoValidade s, int dias, String custo) {
        return produtoRepository.save(Produto.builder().nome(nome).quantidade(qtd)
                .dataValidade(DIA.plusDays(dias)).situacaoValidade(s).estabelecimento(l)
                .precoCusto(custo != null ? new BigDecimal(custo) : null).build());
    }

    private PreferenciaNotificacao preferencia(Usuario u, boolean push, boolean telegram, boolean atencao, LocalTime hora) {
        return preferenciaRepository.save(PreferenciaNotificacao.builder().usuario(u)
                .canalPush(push).canalTelegram(telegram).incluirAtencao(atencao).horarioEnvio(hora)
                .telegramChatId(telegram ? (u.equals(ana) ? 4242L : 4243L) : null).atualizadoEm(AS_8H01).build());
    }

    private void dispositivo(Usuario u, String token) {
        dispositivoRepository.save(DispositivoPush.builder().usuario(u).tokenExpo(token).criadoEm(AS_8H01).build());
    }

    @Test
    void deveEnviarResumoPorPushETelegramComConteudoCorreto() {
        produto(loja, "Leite", 10, SituacaoValidade.CRITICO, 2, "2.50");
        produto(loja, "Iogurte", 4, SituacaoValidade.VENCIDO, -1, null);
        produto(loja, "Arroz", 50, SituacaoValidade.OK, 200, "9.00");
        produto(loja, "Queijo", 3, SituacaoValidade.ATENCAO, 20, null);
        dispositivo(ana, "ExponentPushToken[a1]");
        preferencia(ana, true, true, false, LocalTime.of(8, 0));

        job.processar(AS_8H01);

        ArgumentCaptor<List<MensagemPush>> push = ArgumentCaptor.forClass(List.class);
        verify(expoPushClient).enviar(push.capture());
        MensagemPush msg = push.getValue().get(0);
        assertThat(msg.titulo()).isEqualTo("2 produtos precisam de atenção");
        assertThat(msg.corpo()).contains("1 vencido", "1 crítico", "25,00 em risco").doesNotContain("atenção,");
        assertThat(msg.dados()).containsEntry("tipo", "resumo_diario");

        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(telegramClient).enviarMensagem(eq(4242L), texto.capture());
        assertThat(texto.getValue()).contains("Mercado Sol", "Iogurte (4 un) - vencido há 1 dia",
                "Leite (10 un) - vence em 2 dias").doesNotContain("Arroz", "Queijo");
        // o vencido (data menor) vem antes do crítico
        assertThat(texto.getValue().indexOf("Iogurte")).isLessThan(texto.getValue().indexOf("Leite"));
    }

    @Test
    void deveIncluirAtencaoSomenteQuandoOptado() {
        produto(loja, "Queijo", 3, SituacaoValidade.ATENCAO, 20, null);
        dispositivo(ana, "ExponentPushToken[a1]");
        PreferenciaNotificacao pref = preferencia(ana, true, false, false, LocalTime.of(8, 0));

        job.processar(AS_8H01);
        verifyNoInteractions(telegramClient);
        verify(expoPushClient, never()).enviar(anyList());
    }

    @Test
    void comAtencaoOptadaDeveAvisar() {
        produto(loja, "Queijo", 3, SituacaoValidade.ATENCAO, 20, null);
        dispositivo(ana, "ExponentPushToken[a1]");
        preferencia(ana, true, false, true, LocalTime.of(8, 0));

        job.processar(AS_8H01);

        verify(expoPushClient).enviar(anyList());
    }

    @Test
    void naoDeveEnviarAntesDoHorarioDoUsuario() {
        produto(loja, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        dispositivo(ana, "ExponentPushToken[a1]");
        preferencia(ana, true, false, false, LocalTime.of(9, 0));

        job.processar(AS_8H01);

        verify(expoPushClient, never()).enviar(anyList());
    }

    @Test
    void deveEnviarNoMaximoUmaVezPorDiaECanal() {
        produto(loja, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        dispositivo(ana, "ExponentPushToken[a1]");
        preferencia(ana, true, true, false, LocalTime.of(8, 0));

        job.processar(AS_8H01);
        job.processar(AS_8H01.plusMinutes(1));
        job.processar(AS_8H01.plusHours(5));

        verify(expoPushClient, times(1)).enviar(anyList());
        verify(telegramClient, times(1)).enviarMensagem(anyLong(), anyString());

        // no dia seguinte envia de novo
        job.processar(AS_8H01.plusDays(1));
        verify(expoPushClient, times(2)).enviar(anyList());
    }

    @Test
    void semNadaAAvisarNaoDeveEnviarMensagem() {
        produto(loja, "Arroz", 50, SituacaoValidade.OK, 200, null);
        dispositivo(ana, "ExponentPushToken[a1]");
        preferencia(ana, true, true, false, LocalTime.of(8, 0));

        job.processar(AS_8H01);

        verify(expoPushClient, never()).enviar(anyList());
        verify(telegramClient, never()).enviarMensagem(anyLong(), anyString());
    }

    @Test
    void semDispositivoNaoDeveReservarOEnvioParaPoderEnviarQuandoRegistrar() {
        produto(loja, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        preferencia(ana, true, false, false, LocalTime.of(8, 0));

        job.processar(AS_8H01);
        verify(expoPushClient, never()).enviar(anyList());

        dispositivo(ana, "ExponentPushToken[a1]");
        job.processar(AS_8H01.plusMinutes(1));
        verify(expoPushClient, times(1)).enviar(anyList());
    }

    @Test
    void naoDeveVazarProdutosDeOutraLoja() {
        Estabelecimento outra = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Outra Loja").cnpj("60000000000002").build());
        produto(outra, "Produto Secreto", 1, SituacaoValidade.VENCIDO, -5, null);
        produto(loja, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        preferencia(ana, false, true, false, LocalTime.of(8, 0));

        job.processar(AS_8H01);

        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(telegramClient).enviarMensagem(eq(4242L), texto.capture());
        assertThat(texto.getValue()).contains("Leite").doesNotContain("Secreto", "Outra Loja");
    }

    @Test
    void usuarioInativoOuSemCanalNaoDeveReceber() {
        produto(loja, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        dispositivo(ana, "ExponentPushToken[a1]");
        preferencia(ana, false, false, false, LocalTime.of(8, 0));
        Usuario inativo = usuarioRepository.save(Usuario.builder().nome("Inativo").email("inativo@teste.com")
                .senha("x").role(Role.OPERADOR).estabelecimento(loja).build());
        inativo.setAtivo(false);
        usuarioRepository.save(inativo);
        dispositivo(inativo, "ExponentPushToken[i1]");
        preferencia(inativo, true, false, false, LocalTime.of(8, 0));

        job.processar(AS_8H01);

        verify(expoPushClient, never()).enviar(anyList());
    }

    @Test
    void falhaEmUmUsuarioNaoDeveImpedirOsDemais() {
        produto(loja, "Leite", 10, SituacaoValidade.CRITICO, 2, null);
        Usuario bruno = usuarioRepository.save(Usuario.builder().nome("Bruno").email("bruno.job@teste.com")
                .senha("x").role(Role.OPERADOR).estabelecimento(loja).build());
        preferencia(ana, false, true, false, LocalTime.of(8, 0));
        preferencia(bruno, false, true, false, LocalTime.of(8, 0));
        when(telegramClient.enviarMensagem(anyLong(), anyString()))
                .thenThrow(new IllegalStateException("boom")).thenReturn(true);

        job.processar(AS_8H01);

        verify(telegramClient, times(2)).enviarMensagem(anyLong(), anyString());
    }
}
