package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.OrderItem;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.product WHERE oi.order.id = :orderId ORDER BY oi.id ASC")
    List<OrderItem> findByOrder_IdOrderByIdAsc(@Param("orderId") Long orderId);

    boolean existsByProduct_Id(Long productId);

    @Query("""
            SELECT oi.product.id AS productId,
                   oi.product.code AS productCode,
                   oi.product.name AS productName,
                   oi.product.unit AS unit,
                   oi.product.imagePath AS imagePath,
                   SUM(oi.quantity) AS totalQuantity
            FROM OrderItem oi
            JOIN oi.order o
            JOIN Invoice i ON i.order.id = o.id
            WHERE i.status = :status
              AND i.issuedAt >= :from
              AND i.issuedAt < :toExclusive
            GROUP BY oi.product.id, oi.product.code, oi.product.name, oi.product.unit, oi.product.imagePath
            ORDER BY SUM(oi.quantity) DESC, oi.product.code ASC, oi.product.id ASC
            """)
    List<TopSellingProductView> findTopSellingProducts(
            @Param("status") String status,
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive,
            Pageable pageable
    );
}
