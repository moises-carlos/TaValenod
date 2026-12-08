package com.ursia.tavalendo.modules.notificacao.repository;

import com.ursia.tavalendo.modules.notificacao.model.CanalNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.EnvioResumo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

@Repository
public interface EnvioResumoRepository extends JpaRepository<EnvioResumo, Long> {

    boolean existsByUsuarioIdAndDataEnvioAndCanal(Long usuarioId, LocalDate dataEnvio, CanalNotificacao canal);
}
