package com.ursia.tavalendo.modules.auth.repository;

import com.ursia.tavalendo.modules.auth.model.TokenRefresh;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repositório dos refresh tokens persistidos (somente hash).
 */
@Repository
public interface TokenRefreshRepository extends JpaRepository<TokenRefresh, Long> {

    Optional<TokenRefresh> findByHashToken(String hashToken);

    /** Revoga todos os tokens ainda válidos do usuário (usado ao detectar reuso de token). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE TokenRefresh t SET t.revogado = true WHERE t.usuario.id = :usuarioId AND t.revogado = false")
    int revogarTodosDoUsuario(@Param("usuarioId") Long usuarioId);

    /** Remove tokens expirados para a tabela não crescer indefinidamente. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM TokenRefresh t WHERE t.expiraEm < :limite")
    int apagarExpiradosAntesDe(@Param("limite") LocalDateTime limite);
}
