package com.ursia.tavalendo.modules.notificacao.repository;

import com.ursia.tavalendo.modules.notificacao.dto.ResumoEntregaDTO;
import com.ursia.tavalendo.modules.notificacao.model.NotificacaoDestinatario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificacaoDestinatarioRepository extends JpaRepository<NotificacaoDestinatario, Long> {

    /** Caixa de entrada do usuário, com a notificação carregada junto. */
    @EntityGraph(attributePaths = "notificacao")
    Page<NotificacaoDestinatario> findByUsuarioId(Long usuarioId, Pageable pageable);

    long countByUsuarioIdAndLidaEmIsNull(Long usuarioId);

    Optional<NotificacaoDestinatario> findByNotificacaoIdAndUsuarioId(Long notificacaoId, Long usuarioId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE NotificacaoDestinatario d SET d.lidaEm = :agora WHERE d.usuario.id = :usuarioId AND d.lidaEm IS NULL")
    int marcarTodasComoLidas(@Param("usuarioId") Long usuarioId, @Param("agora") LocalDateTime agora);

    /** Contagens de leitura e de entrega por notificação, para o histórico do ADMIN. */
    @Query("""
            SELECT new com.ursia.tavalendo.modules.notificacao.dto.ResumoEntregaDTO(
                   d.notificacao.id,
                   COUNT(d),
                   SUM(CASE WHEN d.lidaEm IS NOT NULL THEN 1 ELSE 0 END),
                   SUM(CASE WHEN d.statusPush = com.ursia.tavalendo.modules.notificacao.model.StatusEntrega.ENVIADO THEN 1 ELSE 0 END),
                   SUM(CASE WHEN d.statusPush = com.ursia.tavalendo.modules.notificacao.model.StatusEntrega.FALHOU THEN 1 ELSE 0 END),
                   SUM(CASE WHEN d.statusTelegram = com.ursia.tavalendo.modules.notificacao.model.StatusEntrega.ENVIADO THEN 1 ELSE 0 END),
                   SUM(CASE WHEN d.statusTelegram = com.ursia.tavalendo.modules.notificacao.model.StatusEntrega.FALHOU THEN 1 ELSE 0 END))
              FROM NotificacaoDestinatario d
             WHERE d.notificacao.id IN :ids
             GROUP BY d.notificacao.id
            """)
    List<ResumoEntregaDTO> resumirEntregas(@Param("ids") Collection<Long> ids);
}
