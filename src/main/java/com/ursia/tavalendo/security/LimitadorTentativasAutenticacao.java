package com.ursia.tavalendo.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limita a taxa de requisições nas rotas de login e refresh, por IP, para dificultar
 * ataques de força bruta. Usa janela deslizante em memória: vale por instância da API
 * (com várias instâncias, o limite efetivo é multiplicado; nesse caso migrar para Redis/gateway).
 * Excedido o limite, responde 429 com o cabeçalho {@code Retry-After}.
 *
 * <p>O IP vem de {@code getRemoteAddr()}. Atrás de proxy/load balancer, configure
 * {@code server.forward-headers-strategy=native} (variável {@code FORWARD_HEADERS_STRATEGY}) para
 * que ele reflita o cliente real; sem isso todos os usuários compartilham o IP do proxy.
 */
@Component
public class LimitadorTentativasAutenticacao extends OncePerRequestFilter {

    private static final String ROTA_LOGIN = "/api/v1/auth/login";
    private static final String ROTA_REFRESH = "/api/v1/auth/refresh";

    private final Clock clock;
    private final int maxLogin;
    private final int maxRefresh;
    private final long janelaMillis;
    private final Map<String, Deque<Long>> tentativas = new ConcurrentHashMap<>();

    public LimitadorTentativasAutenticacao(
            Clock clock,
            @Value("${tavalendo.rate-limit.login.max-requisicoes:5}") int maxLogin,
            @Value("${tavalendo.rate-limit.refresh.max-requisicoes:30}") int maxRefresh,
            @Value("${tavalendo.rate-limit.janela-segundos:60}") long janelaSegundos
    ) {
        this.clock = clock;
        this.maxLogin = maxLogin;
        this.maxRefresh = maxRefresh;
        this.janelaMillis = janelaSegundos * 1000;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = request.getRequestURI();
        return !(ROTA_LOGIN.equals(caminho) || ROTA_REFRESH.equals(caminho))
                || !"POST".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String caminho = request.getRequestURI();
        int limite = ROTA_LOGIN.equals(caminho) ? maxLogin : maxRefresh;
        String chave = caminho + "|" + request.getRemoteAddr();

        long retryAfterSegundos = tentar(chave, limite);
        if (retryAfterSegundos > 0) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(retryAfterSegundos));
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                    "{\"dados\":null,\"mensagem\":\"Muitas tentativas. Tente novamente em instantes.\","
                            + "\"status\":429,\"timestamp\":\"" + LocalDateTime.now(clock) + "\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    /**
     * Remove periodicamente as janelas sem tentativas recentes, para o mapa não crescer
     * sem limite com IPs que passaram uma vez só.
     */
    @Scheduled(fixedDelayString = "${tavalendo.rate-limit.limpeza-ms:300000}")
    void limparJanelasExpiradas() {
        long agora = clock.millis();
        tentativas.entrySet().removeIf(entrada -> {
            Deque<Long> janela = entrada.getValue();
            synchronized (janela) {
                return janela.isEmpty() || agora - janela.peekLast() >= janelaMillis;
            }
        });
    }

    /** Quantidade de chaves (rota|IP) em memória; usado em testes. */
    int chavesEmMemoria() {
        return tentativas.size();
    }

    /**
     * Registra a tentativa. Retorna 0 se permitida, ou os segundos até liberar se o limite estourou.
     */
    private long tentar(String chave, int limite) {
        long agora = clock.millis();
        Deque<Long> janela = tentativas.computeIfAbsent(chave, k -> new ArrayDeque<>());
        synchronized (janela) {
            while (!janela.isEmpty() && agora - janela.peekFirst() >= janelaMillis) {
                janela.pollFirst();
            }
            if (janela.size() >= limite) {
                long espera = janelaMillis - (agora - janela.peekFirst());
                return Math.max(1, (espera + 999) / 1000);
            }
            janela.addLast(agora);
            return 0;
        }
    }
}
