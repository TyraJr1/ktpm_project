package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.PaymentEvent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, Long> {

    @Query("""
            SELECT pe FROM PaymentEvent pe
            JOIN FETCH pe.recordedBy
            LEFT JOIN FETCH pe.verifiedBy
            JOIN FETCH pe.operationRequest
            WHERE pe.saleRequest.id = :saleRequestId
            ORDER BY pe.createdAt ASC, pe.id ASC
            """)
    List<PaymentEvent> findBySaleRequest_IdOrderByCreatedAtAscIdAsc(@Param("saleRequestId") Long saleRequestId);

    Optional<PaymentEvent> findByIdAndSaleRequest_Id(Long id, Long saleRequestId);

    boolean existsByRecordedBy_IdOrVerifiedBy_Id(Long recordedById, Long verifiedById);
}
