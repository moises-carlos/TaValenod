package com.ursia.tavalendo.modules.auth.service;

import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.auth.dto.LoginRequestDTO;
import com.ursia.tavalendo.modules.auth.dto.LoginResponseDTO;
import com.ursia.tavalendo.modules.auth.dto.RefreshRequestDTO;
import com.ursia.tavalendo.modules.auth.model.TokenRefresh;
import com.ursia.tavalendo.modules.auth.repository.TokenRefreshRepository;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import com.ursia.tavalendo.security.VerificadorAssinatura;
import com.ursia.tavalendo.security.jwt.ProvedorTokenJwt;
import com.ursia.tavalendo.security.jwt.UtilHashToken;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Serviço responsável pelo fluxo de autenticação.
 * Realiza login via AuthenticationManager do Spring Security, emite access e refresh tokens JWT
 * e controla o ciclo de vida do refresh token: cada token é de uso único (rotação), pode ser
 * revogado no logout e, se um token já usado for reapresentado, todos os tokens do usuário
 * são revogados.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String MENSAGEM_REFRESH_INVALIDO = "Refresh token inválido ou expirado.";

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final TokenRefreshRepository tokenRefreshRepository;
    private final MeterRegistry meterRegistry;
    private final ProvedorTokenJwt provedorTokenJwt;
    private final Clock clock;
    private final VerificadorAssinatura verificadorAssinatura;

    @Transactional
    public LoginResponseDTO login(LoginRequestDTO dto) {
        String email = dto.email().trim().toLowerCase();
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, dto.senha())
            );
        } catch (AuthenticationException e) {
            meterRegistry.counter("tavalendo.login", "resultado", "falha").increment();
            throw new RegraNegocioException("E-mail ou senha inválidos.");
        }

        Usuario usuario = usuarioRepository.findByEmailAndAtivoTrue(email)
                .orElseThrow(() -> new RegraNegocioException("Usuário não encontrado."));
        // Só depois de validar a senha, para não revelar a situação da loja a quem não tem a credencial.
        verificadorAssinatura.exigirAcessoLiberado(email);

        meterRegistry.counter("tavalendo.login", "resultado", "sucesso").increment();
        return emitirTokens(usuario);
    }

    /**
     * Troca um refresh token válido por um novo par de tokens. O token apresentado é revogado.
     * {@code noRollbackFor} garante que a revogação em massa por reuso seja gravada
     * mesmo quando a requisição termina em erro.
     */
    @Transactional(noRollbackFor = RegraNegocioException.class)
    public LoginResponseDTO refresh(RefreshRequestDTO dto) {
        String token = dto.refreshToken();
        if (!provedorTokenJwt.validarToken(token, ProvedorTokenJwt.TIPO_REFRESH)) {
            throw new RegraNegocioException(MENSAGEM_REFRESH_INVALIDO);
        }

        TokenRefresh registro = tokenRefreshRepository
                .findByHashToken(UtilHashToken.sha256Hex(token))
                .orElseThrow(() -> new RegraNegocioException(MENSAGEM_REFRESH_INVALIDO));

        if (registro.isRevogado()) {
            // Token já usado ou revogado sendo reapresentado: possível roubo, derruba todas as sessões.
            Long usuarioId = registro.getUsuario().getId();
            tokenRefreshRepository.revogarTodosDoUsuario(usuarioId);
            log.warn("Reuso de refresh token detectado; sessões do usuário {} revogadas.", usuarioId);
            throw new RegraNegocioException(MENSAGEM_REFRESH_INVALIDO);
        }

        String email = provedorTokenJwt.extrairSubject(token);
        Usuario usuario = usuarioRepository.findByEmailAndAtivoTrue(email)
                .orElseThrow(() -> new RegraNegocioException("Usuário não encontrado."));
        verificadorAssinatura.exigirAcessoLiberado(email);

        registro.setRevogado(true);
        tokenRefreshRepository.save(registro);

        return emitirTokens(usuario);
    }

    /** Revoga o refresh token informado. É idempotente: token desconhecido não gera erro. */
    @Transactional
    public void logout(RefreshRequestDTO dto) {
        tokenRefreshRepository.findByHashToken(UtilHashToken.sha256Hex(dto.refreshToken()))
                .ifPresent(registro -> {
                    registro.setRevogado(true);
                    tokenRefreshRepository.save(registro);
                });
    }

    private LoginResponseDTO emitirTokens(Usuario usuario) {
        String role = usuario.getRole().name();
        String accessToken = provedorTokenJwt.gerarAccessToken(usuario.getEmail(), role);
        String refreshToken = provedorTokenJwt.gerarRefreshToken(usuario.getEmail(), role);

        tokenRefreshRepository.save(TokenRefresh.builder()
                .usuario(usuario)
                .hashToken(UtilHashToken.sha256Hex(refreshToken))
                .expiraEm(LocalDateTime.ofInstant(
                        provedorTokenJwt.extrairExpiracao(refreshToken), clock.getZone()))
                .revogado(false)
                .criadoEm(LocalDateTime.now(clock))
                .build());

        return new LoginResponseDTO(
                accessToken,
                refreshToken,
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getRole(),
                usuario.getEstabelecimento() != null ? usuario.getEstabelecimento().getId() : null,
                usuario.getRede() != null ? usuario.getRede().getId() : null
        );
    }
}
