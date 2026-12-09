package com.ursia.tavalendo.modules.admin.repository;

import com.ursia.tavalendo.modules.admin.model.LembreteAssinatura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

@Repository
public interface LembreteAssinaturaRepository extends JpaRepository<LembreteAssinatura, Long> {

    boolean existsByEstabelecimentoIdAndVencimentoAndEtapa(Long estabelecimentoId, LocalDate vencimento, String etapa);
}
