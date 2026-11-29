package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.AuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    boolean existsByActor_Id(Long actorId);

    List<AuditLog> findByOperationRequest_IdOrderByCreatedAtAsc(String operationRequestId);
}
