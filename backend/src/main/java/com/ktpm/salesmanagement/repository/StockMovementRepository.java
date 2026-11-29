package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.StockMovement;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    boolean existsByProduct_Id(Long productId);

    boolean existsByPerformedBy_Id(Long performedById);

    @Query("""
            SELECT sm FROM StockMovement sm
            JOIN FETCH sm.product p
            JOIN FETCH sm.performedBy u
            JOIN FETCH sm.operationRequest op
            LEFT JOIN FETCH sm.receiptItem pri
            LEFT JOIN FETCH pri.receipt pr
            LEFT JOIN FETCH sm.orderItem oi
            LEFT JOIN FETCH oi.order o
            WHERE sm.operationRequest.id = :opId
            ORDER BY sm.id ASC
            """)
    List<StockMovement> findByOperationRequest_IdOrderByIdAsc(@Param("opId") String opId);

    @Query(
            value = """
                    SELECT sm FROM StockMovement sm
                    JOIN FETCH sm.product p
                    JOIN FETCH sm.performedBy u
                    JOIN FETCH sm.operationRequest op
                    LEFT JOIN FETCH sm.receiptItem pri
                    LEFT JOIN FETCH pri.receipt pr
                    LEFT JOIN FETCH sm.orderItem oi
                    LEFT JOIN FETCH oi.order o
                    WHERE (:query IS NULL
                           OR LOWER(p.code) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(op.id) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:productId IS NULL OR p.id = :productId)
                      AND (:movementType IS NULL OR sm.movementType = :movementType)
                      AND (:from IS NULL OR sm.createdAt >= :from)
                      AND (:toExclusive IS NULL OR sm.createdAt < :toExclusive)
                    ORDER BY sm.createdAt DESC, sm.id DESC
                    """,
            countQuery = """
                    SELECT COUNT(sm) FROM StockMovement sm
                    JOIN sm.product p
                    JOIN sm.operationRequest op
                    WHERE (:query IS NULL
                           OR LOWER(p.code) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(op.id) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:productId IS NULL OR p.id = :productId)
                      AND (:movementType IS NULL OR sm.movementType = :movementType)
                      AND (:from IS NULL OR sm.createdAt >= :from)
                      AND (:toExclusive IS NULL OR sm.createdAt < :toExclusive)
                    """
    )
    Page<StockMovement> search(
            @Param("query") String query,
            @Param("productId") Long productId,
            @Param("movementType") String movementType,
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive,
            Pageable pageable
    );
}
