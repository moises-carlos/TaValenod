package com.ursia.tavalendo.modules.notificacao.repository;

import com.ursia.tavalendo.modules.notificacao.model.PreferenciaNotificacao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PreferenciaNotificacaoRepository extends JpaRepository<PreferenciaNotificacao, Long> {

    Optional<PreferenciaNotificacao> findByUsuarioId(Long usuarioId);

    Optional<PreferenciaNotificacao> findByTelegramChatId(Long telegramChatId);

    @EntityGraph(attributePaths = "usuario")
    List<PreferenciaNotificacao> findByUsuarioIdIn(Collection<Long> usuarioIds);

    /** Preferências com algum canal ativo, de usuários ativos de lojas com a assinatura em dia. */
    @Query("""
            SELECT p FROM PreferenciaNotificacao p
              JOIN FETCH p.usuario u
              JOIN FETCH u.estabelecimento e
             WHERE (p.canalPush = true OR p.canalTelegram = true)
               AND u.ativo = true
               AND e.situacaoAssinatura = com.ursia.tavalendo.modules.usuario.model.SituacaoAssinatura.ATIVA
            """)
    List<PreferenciaNotificacao> buscarAtivasParaEnvio();
}
