package com.ursia.tavalendo.modules.notificacao.repository;

import com.ursia.tavalendo.modules.notificacao.model.DispositivoPush;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface DispositivoPushRepository extends JpaRepository<DispositivoPush, Long> {

    Optional<DispositivoPush> findByTokenExpo(String tokenExpo);

    List<DispositivoPush> findByUsuarioId(Long usuarioId);

    @Transactional
    void deleteByTokenExpoAndUsuarioId(String tokenExpo, Long usuarioId);

    @Transactional
    void deleteByTokenExpo(String tokenExpo);
}
