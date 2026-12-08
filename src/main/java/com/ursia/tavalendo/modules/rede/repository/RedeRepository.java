package com.ursia.tavalendo.modules.rede.repository;

import com.ursia.tavalendo.modules.rede.model.Rede;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RedeRepository extends JpaRepository<Rede, Long> {
}
