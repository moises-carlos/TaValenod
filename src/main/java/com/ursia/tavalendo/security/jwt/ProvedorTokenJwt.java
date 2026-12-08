package com.ursia.tavalendo.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Componente responsável pela geração e validação de tokens JWT,
 * utilizando a biblioteca jjwt (assinatura HMAC-SHA256).
 */
@Component
public class ProvedorTokenJwt {

    private final SecretKey chaveSecreta;
    private final long validadeAccessTokenSegundos;
    private final long validadeRefreshTokenSegundos;
    private final Clock clock;

    public ProvedorTokenJwt(
            @Value("${security.jwt.secret}") String segredo,
            @Value("${security.jwt.access-expiration-seconds:3600}") long validadeAccessTokenSegundos,
            @Value("${security.jwt.refresh-expiration-seconds:604800}") long validadeRefreshTokenSegundos,
            Clock clock
    ) {
        this.chaveSecreta = Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8));
        this.validadeAccessTokenSegundos = validadeAccessTokenSegundos;
        this.validadeRefreshTokenSegundos = validadeRefreshTokenSegundos;
        this.clock = clock;
    }

    /** Valor do claim {@code tipo} para tokens de acesso. */
    public static final String TIPO_ACCESS = "access";

    /** Valor do claim {@code tipo} para tokens de renovação. */
    public static final String TIPO_REFRESH = "refresh";

    private static final String CLAIM_TIPO = "tipo";

    public String gerarAccessToken(String subject, String role) {
        return gerarToken(subject, role, TIPO_ACCESS, validadeAccessTokenSegundos);
    }

    public String gerarRefreshToken(String subject, String role) {
        return gerarToken(subject, role, TIPO_REFRESH, validadeRefreshTokenSegundos);
    }

    private String gerarToken(String subject, String role, String tipo, long validadeSegundos) {
        Instant agora = Instant.now(clock);
        Instant expiracao = agora.plusSeconds(validadeSegundos);

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .claim("role", role)
                .claim(CLAIM_TIPO, tipo)
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiracao))
                .signWith(chaveSecreta)
                .compact();
    }

    public boolean validarToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(chaveSecreta)
                    .clock(() -> Date.from(Instant.now(clock)))
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Valida assinatura, expiração e se o token é do tipo esperado (access ou refresh). */
    public boolean validarToken(String token, String tipoEsperado) {
        if (!validarToken(token)) {
            return false;
        }
        return tipoEsperado.equals(extrairClaims(token).get(CLAIM_TIPO, String.class));
    }

    public String extrairSubject(String token) {
        return extrairClaims(token).getSubject();
    }

    public Instant extrairExpiracao(String token) {
        return extrairClaims(token).getExpiration().toInstant();
    }

    public String extrairRole(String token) {
        return extrairClaims(token).get("role", String.class);
    }

    private Claims extrairClaims(String token) {
        return Jwts.parser()
                .verifyWith(chaveSecreta)
                .clock(() -> Date.from(Instant.now(clock)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}