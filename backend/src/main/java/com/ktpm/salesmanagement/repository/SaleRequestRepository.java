package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.SaleRequest;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SaleRequestRepository extends JpaRepository<SaleRequest, Long> {

    Optional<SaleRequest> findByRequestCode(String requestCode);

    boolean existsByCreatedBy_Id(Long userId);

    long countBySaleStatusIn(Collection<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sr FROM SaleRequest sr WHERE sr.requestCode = :requestCode")
    Optional<SaleRequest> findByRequestCodeForUpdate(@Param("requestCode") String requestCode);

    @Query(
            value = """
                    SELECT sr FROM SaleRequest sr
                    LEFT JOIN FETCH sr.customer c
                    JOIN FETCH sr.createdBy u
                    LEFT JOIN Order o ON o.saleRequest.id = sr.id
                    LEFT JOIN Invoice i ON i.order.id = o.id
                    WHERE (:requestCode IS NULL OR LOWER(sr.requestCode) LIKE LOWER(CONCAT('%', :requestCode, '%')))
                      AND (:invoiceCode IS NULL OR (i.invoiceCode IS NOT NULL AND LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :invoiceCode, '%'))))
                      AND (:saleStatus IS NULL OR sr.saleStatus = :saleStatus)
                      AND (:from IS NULL OR sr.closedAt >= :from)
                      AND (:toExclusive IS NULL OR sr.closedAt < :toExclusive)
                    ORDER BY sr.closedAt DESC, sr.id DESC
                    """,
            countQuery = """
                    SELECT COUNT(sr) FROM SaleRequest sr
                    LEFT JOIN Order o ON o.saleRequest.id = sr.id
                    LEFT JOIN Invoice i ON i.order.id = o.id
                    WHERE (:requestCode IS NULL OR LOWER(sr.requestCode) LIKE LOWER(CONCAT('%', :requestCode, '%')))
                      AND (:invoiceCode IS NULL OR (i.invoiceCode IS NOT NULL AND LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :invoiceCode, '%'))))
                      AND (:saleStatus IS NULL OR sr.saleStatus = :saleStatus)
                      AND (:from IS NULL OR sr.closedAt >= :from)
                      AND (:toExclusive IS NULL OR sr.closedAt < :toExclusive)
                    """
    )
    Page<SaleRequest> search(
            @Param("requestCode") String requestCode,
            @Param("invoiceCode") String invoiceCode,
            @Param("saleStatus") String saleStatus,
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive,
            Pageable pageable
    );
}
