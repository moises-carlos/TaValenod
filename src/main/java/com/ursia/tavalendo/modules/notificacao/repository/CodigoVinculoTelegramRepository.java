package com.ursia.tavalendo.modules.notificacao.repository;

import com.ursia.tavalendo.modules.notificacao.model.CodigoVinculoTelegram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface CodigoVinculoTelegramRepository extends JpaRepository<CodigoVinculoTelegram, Long> {

    Optional<CodigoVinculoTelegram> findByCodigoAndUsadoFalse(String codigo);

    boolean existsByCodigo(String codigo);

    @Transactional
    void deleteByUsuarioId(Long usuarioId);

    @Transactional
    void deleteByExpiraEmBefore(LocalDateTime limite);
}
