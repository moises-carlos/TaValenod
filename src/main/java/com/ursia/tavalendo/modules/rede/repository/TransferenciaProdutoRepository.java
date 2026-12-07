package com.ursia.tavalendo.modules.rede.repository;

import com.ursia.tavalendo.modules.rede.model.TransferenciaProduto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TransferenciaProdutoRepository extends JpaRepository<TransferenciaProduto, Long> {

    Page<TransferenciaProduto> findByRedeId(Long redeId, Pageable pageable);
}
