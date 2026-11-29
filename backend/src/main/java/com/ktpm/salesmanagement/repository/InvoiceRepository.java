package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.Invoice;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByOrder_Id(Long orderId);

    boolean existsByInvoiceCodeIgnoreCase(String invoiceCode);

    long countByStatus(String status);

    @Query("""
            SELECT i FROM Invoice i
            JOIN FETCH i.order o
            LEFT JOIN FETCH o.customer c
            JOIN FETCH o.seller s
            WHERE i.id = :id
            """)
    Optional<Invoice> findDetailById(@Param("id") Long id);

    @Query(
            value = """
                    SELECT i FROM Invoice i
                    JOIN FETCH i.order o
                    LEFT JOIN FETCH o.customer c
                    JOIN FETCH o.seller s
                    WHERE i.status = 'COMPLETED'
                      AND (:invoiceCode IS NULL OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :invoiceCode, '%')))
                      AND (:orderCode IS NULL OR LOWER(o.orderCode) LIKE LOWER(CONCAT('%', :orderCode, '%')))
                      AND (:query IS NULL
                           OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(o.orderCode) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:customerId IS NULL OR c.id = :customerId)
                      AND (:paymentMethod IS NULL OR i.paymentMethod = :paymentMethod)
                      AND (:from IS NULL OR i.issuedAt >= :from)
                      AND (:toExclusive IS NULL OR i.issuedAt < :toExclusive)
                    ORDER BY i.issuedAt DESC, i.id DESC
                    """,
            countQuery = """
                    SELECT COUNT(i) FROM Invoice i
                    JOIN i.order o
                    WHERE i.status = 'COMPLETED'
                      AND (:invoiceCode IS NULL OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :invoiceCode, '%')))
                      AND (:orderCode IS NULL OR LOWER(o.orderCode) LIKE LOWER(CONCAT('%', :orderCode, '%')))
                      AND (:query IS NULL
                           OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(o.orderCode) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:customerId IS NULL OR o.customer.id = :customerId)
                      AND (:paymentMethod IS NULL OR i.paymentMethod = :paymentMethod)
                      AND (:from IS NULL OR i.issuedAt >= :from)
                      AND (:toExclusive IS NULL OR i.issuedAt < :toExclusive)
                    """
    )
    Page<Invoice> search(
            @Param("invoiceCode") String invoiceCode,
            @Param("orderCode") String orderCode,
            @Param("query") String query,
            @Param("customerId") Long customerId,
            @Param("paymentMethod") String paymentMethod,
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(i.totalAmount), 0)
            FROM Invoice i
            WHERE i.status = :status
              AND i.issuedAt >= :from
              AND i.issuedAt < :toExclusive
            """)
    BigDecimal sumTotalAmountByStatusAndDateRange(
            @Param("status") String status,
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive
    );

    @Query("""
            SELECT COUNT(i)
            FROM Invoice i
            WHERE i.status = :status
              AND i.issuedAt >= :from
              AND i.issuedAt < :toExclusive
            """)
    long countByStatusAndDateRange(
            @Param("status") String status,
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive
    );
}
