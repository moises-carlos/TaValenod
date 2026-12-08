package com.ursia.tavalendo.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A limpeza periódica remove as janelas de IPs sem tentativas recentes e mantém as ativas.
 */
class LimitadorTentativasAutenticacaoTest {

    /** Relógio que só anda quando o teste manda. */
    private static final class RelogioManual extends Clock {
        private final AtomicLong millis = new AtomicLong(1_000_000L);

        void avancarSegundos(long segundos) {
            millis.addAndGet(segundos * 1000);
        }

        @Override public ZoneId getZone() { return ZoneId.of("America/Recife"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(millis.get()); }
    }

    private final RelogioManual relogio = new RelogioManual();
    private final LimitadorTentativasAutenticacao limitador =
            new LimitadorTentativasAutenticacao(relogio, 5, 30, 60);

    private void tentarLogin(String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr(ip);
        limitador.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }

    @Test
    void limpezaRemoveSomenteJanelasExpiradas() throws Exception {
        tentarLogin("10.0.0.1");
        relogio.avancarSegundos(50);
        tentarLogin("10.0.0.2");
        assertThat(limitador.chavesEmMemoria()).isEqualTo(2);

        // 61 s depois da primeira tentativa: só a janela do 10.0.0.1 expirou.
        relogio.avancarSegundos(11);
        limitador.limparJanelasExpiradas();
        assertThat(limitador.chavesEmMemoria()).isEqualTo(1);

        relogio.avancarSegundos(60);
        limitador.limparJanelasExpiradas();
        assertThat(limitador.chavesEmMemoria()).isZero();
    }
}
