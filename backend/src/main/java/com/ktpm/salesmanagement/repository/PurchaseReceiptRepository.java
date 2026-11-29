package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.PurchaseReceipt;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseReceiptRepository extends JpaRepository<PurchaseReceipt, Long> {

    boolean existsByReceiptCodeIgnoreCase(String receiptCode);

    boolean existsBySupplier_Id(Long supplierId);

    boolean existsByCreatedBy_IdOrConfirmedBy_Id(Long createdById, Long confirmedById);

    long countByStatus(String status);

    @Query("""
            SELECT pr FROM PurchaseReceipt pr
            JOIN FETCH pr.supplier s
            JOIN FETCH pr.createdBy cb
            LEFT JOIN FETCH pr.confirmedBy cfb
            WHERE pr.id = :id
            """)
    Optional<PurchaseReceipt> findDetailById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pr FROM PurchaseReceipt pr WHERE pr.id = :id")
    Optional<PurchaseReceipt> findByIdForUpdate(@Param("id") Long id);

    @Query(
            value = """
                    SELECT pr FROM PurchaseReceipt pr
                    JOIN FETCH pr.supplier s
                    JOIN FETCH pr.createdBy cb
                    LEFT JOIN FETCH pr.confirmedBy cfb
                    WHERE (:query IS NULL
                           OR LOWER(pr.receiptCode) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:supplierId IS NULL OR s.id = :supplierId)
                      AND (:status IS NULL OR pr.status = :status)
                      AND (:from IS NULL OR pr.createdAt >= :from)
                      AND (:toExclusive IS NULL OR pr.createdAt < :toExclusive)
                    ORDER BY pr.createdAt DESC, pr.id DESC
                    """,
            countQuery = """
                    SELECT COUNT(pr) FROM PurchaseReceipt pr
                    JOIN pr.supplier s
                    WHERE (:query IS NULL
                           OR LOWER(pr.receiptCode) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:supplierId IS NULL OR s.id = :supplierId)
                      AND (:status IS NULL OR pr.status = :status)
                      AND (:from IS NULL OR pr.createdAt >= :from)
                      AND (:toExclusive IS NULL OR pr.createdAt < :toExclusive)
                    """
    )
    Page<PurchaseReceipt> search(
            @Param("query") String query,
            @Param("supplierId") Long supplierId,
            @Param("status") String status,
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive,
            Pageable pageable
    );
}
