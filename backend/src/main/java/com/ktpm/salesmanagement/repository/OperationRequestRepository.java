package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.OperationRequest;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OperationRequestRepository extends JpaRepository<OperationRequest, String> {

    boolean existsByActor_Id(Long actorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OperationRequest o WHERE o.id = :id")
    Optional<OperationRequest> findByIdForUpdate(@Param("id") String id);

    @Query("SELECT o FROM OperationRequest o JOIN FETCH o.actor LEFT JOIN FETCH o.receipt WHERE o.id = :id")
    Optional<OperationRequest> findDetailById(@Param("id") String id);

    @Query("SELECT o FROM OperationRequest o JOIN FETCH o.actor WHERE o.saleRequest.id = :saleRequestId ORDER BY o.createdAt DESC")
    List<OperationRequest> findBySaleRequest_IdOrderByCreatedAtDesc(@Param("saleRequestId") Long saleRequestId);

    @Query(
            value = "SELECT o FROM OperationRequest o JOIN FETCH o.actor LEFT JOIN FETCH o.receipt WHERE o.operationType IN :types ORDER BY o.createdAt DESC",
            countQuery = "SELECT COUNT(o) FROM OperationRequest o WHERE o.operationType IN :types"
    )
    Page<OperationRequest> findByOperationTypeInOrderByCreatedAtDesc(
            @Param("types") Collection<String> types,
            Pageable pageable
    );

    @Modifying
    @Query("""
            UPDATE OperationRequest o
            SET o.status = 'PROCESSING', o.errorCode = NULL, o.completedAt = NULL, o.updatedAt = :now
            WHERE o.id = :id AND o.actor.id = :actorId AND o.status = 'FAILED_NO_COMMIT'
            """)
    int transitionFailedToProcessing(
            @Param("id") String id,
            @Param("actorId") Long actorId,
            @Param("now") Instant now
    );
}
