package com.ursia.tavalendo.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Impede que a aplicação suba em produção com segredos fracos ou com os valores
 * padrão de desenvolvimento (chave JWT e senha do administrador).
 */
@Profile("prod")
@Component
public class ValidadorSegredosProducao {

    private static final int TAMANHO_MINIMO_SEGREDO_JWT = 32;

    @Value("${security.jwt.secret}")
    private String segredoJwt;

    @Value("${admin.senha}")
    private String senhaAdmin;

    @PostConstruct
    void validar() {
        if (segredoJwt == null
                || segredoJwt.getBytes(StandardCharsets.UTF_8).length < TAMANHO_MINIMO_SEGREDO_JWT
                || segredoJwt.contains("padrao-desenvolvimento")) {
            throw new IllegalStateException(
                    "SECURITY_JWT_SECRET inválido para produção: use um segredo aleatório com pelo menos "
                            + TAMANHO_MINIMO_SEGREDO_JWT + " bytes.");
        }
        if (senhaAdmin == null || senhaAdmin.length() < 12 || senhaAdmin.equals("troque-em-producao")) {
            throw new IllegalStateException(
                    "ADMIN_SENHA inválida para produção: defina uma senha forte (mínimo de 12 caracteres).");
        }
    }
}
