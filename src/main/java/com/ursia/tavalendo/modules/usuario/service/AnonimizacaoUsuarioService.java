package com.ursia.tavalendo.modules.usuario.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Anonimização de usuários desativados (LGPD). Para cada usuário inativo há mais tempo que o
 * prazo de retenção: remove dispositivos, vínculo do Telegram, preferências, códigos de vínculo e
 * sessões; troca nome e e-mail por valores genéricos e reescreve o e-mail nos campos de auditoria
 * ({@code criado_por}/{@code atualizado_por}). O registro e o histórico operacional permanecem,
 * sem identificar a pessoa. O processo é idempotente.
 */
@Slf4j
@Service
public class AnonimizacaoUsuarioService {

    public static final String DOMINIO_ANONIMO = "@anonimizado.invalid";
    private static final String NOME_ANONIMO = "Usuário anonimizado";

    /** Tabelas com colunas de auditoria (EntidadeBase). */
    private static final List<String> TABELAS_AUDITADAS = List.of(
            "usuarios", "estabelecimentos", "produtos", "movimentacoes_baixa", "transferencias_produto", "redes");

    @PersistenceContext
    private EntityManager em;

    /** Anonimiza os usuários inativos cuja última alteração é anterior ao limite. Retorna quantos foram tratados. */
    @Transactional
    public int anonimizarInativosAntesDe(LocalDateTime limite) {
        @SuppressWarnings("unchecked")
        List<Object[]> alvos = em.createNativeQuery("""
                        SELECT id, email FROM usuarios
                         WHERE ativo = false AND atualizado_em < :limite AND email NOT LIKE :dominio
                        """)
                .setParameter("limite", limite)
                .setParameter("dominio", "%" + DOMINIO_ANONIMO)
                .getResultList();
        for (Object[] alvo : alvos) {
            anonimizar(((Number) alvo[0]).longValue(), (String) alvo[1]);
        }
        return alvos.size();
    }

    private void anonimizar(long id, String emailAntigo) {
        String emailAnonimo = "anonimo-" + id + DOMINIO_ANONIMO;

        for (String tabela : List.of("dispositivos_push", "codigos_vinculo_telegram", "preferencias_notificacao",
                "envios_resumo", "refresh_tokens")) {
            em.createNativeQuery("DELETE FROM " + tabela + " WHERE usuario_id = :id")
                    .setParameter("id", id).executeUpdate();
        }
        for (String tabela : TABELAS_AUDITADAS) {
            em.createNativeQuery("UPDATE " + tabela + " SET criado_por = :novo WHERE criado_por = :antigo")
                    .setParameter("novo", emailAnonimo).setParameter("antigo", emailAntigo).executeUpdate();
            em.createNativeQuery("UPDATE " + tabela + " SET atualizado_por = :novo WHERE atualizado_por = :antigo")
                    .setParameter("novo", emailAnonimo).setParameter("antigo", emailAntigo).executeUpdate();
        }
        // Senha inutilizada: um hash BCrypt nunca coincide com "!".
        em.createNativeQuery("UPDATE usuarios SET nome = :nome, email = :email, senha = '!' WHERE id = :id")
                .setParameter("nome", NOME_ANONIMO).setParameter("email", emailAnonimo)
                .setParameter("id", id).executeUpdate();
        log.info("Usuário {} anonimizado por retenção (LGPD).", id);
    }
}
