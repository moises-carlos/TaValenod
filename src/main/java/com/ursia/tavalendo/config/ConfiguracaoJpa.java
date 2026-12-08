package com.ursia.tavalendo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Configuração de persistência JPA da aplicação.
 * Habilita a auditoria automática (@EnableJpaAuditing) para preenchimento
 * dos campos de criação e atualização (data e usuário) nas entidades que herdam de EntidadeBase.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class ConfiguracaoJpa {

    /** Identificador gravado quando a operação não tem usuário logado (seed, jobs). */
    public static final String AUDITOR_SISTEMA = "sistema";

    /** Resolve o auditor como o e-mail do usuário autenticado, ou "sistema" se não houver. */
    @Bean
    public AuditorAware<String> auditorAware() {
        return () -> {
            Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
            if (autenticacao == null || !autenticacao.isAuthenticated()
                    || autenticacao instanceof AnonymousAuthenticationToken) {
                return Optional.of(AUDITOR_SISTEMA);
            }
            return Optional.of(autenticacao.getName());
        };
    }
}
