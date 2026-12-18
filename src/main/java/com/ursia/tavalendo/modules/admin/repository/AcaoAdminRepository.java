package com.ursia.tavalendo.modules.admin.repository;

import com.ursia.tavalendo.modules.admin.model.AcaoAdmin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AcaoAdminRepository extends JpaRepository<AcaoAdmin, Long>, JpaSpecificationExecutor<AcaoAdmin> {
}
