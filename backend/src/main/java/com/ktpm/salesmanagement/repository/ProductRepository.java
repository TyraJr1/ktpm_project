package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.Product;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByCodeIgnoreCase(String code);

    boolean existsByCategory_Id(Long categoryId);

    long countByCategory_Id(Long categoryId);

    long countByStatus(String status);

    @Query("SELECT COALESCE(SUM(p.stockQuantity), 0) FROM Product p")
    long sumTotalStockQuantity();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.stockQuantity = 0")
    long countOutOfStock();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.stockQuantity >= 1 AND p.stockQuantity <= 10")
    long countLowStock();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.stockQuantity < 0")
    long countNegativeStock();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id IN :ids ORDER BY p.id ASC")
    List<Product> findAllByIdInOrderByIdAscForUpdate(@Param("ids") Collection<Long> ids);

    @Query(
            value = """
                    SELECT p FROM Product p JOIN FETCH p.category c
                    WHERE (:query IS NULL
                           OR LOWER(p.code) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:categoryId IS NULL OR c.id = :categoryId)
                      AND (:status IS NULL OR p.status = :status)
                      AND (:alertLevel IS NULL
                           OR (:alertLevel = 'OUT_OF_STOCK' AND p.stockQuantity = 0)
                           OR (:alertLevel = 'LOW_STOCK' AND p.stockQuantity >= 1 AND p.stockQuantity <= 10)
                           OR (:alertLevel = 'NORMAL' AND p.stockQuantity > 10)
                           OR (:alertLevel = 'ANOMALY' AND p.stockQuantity < 0))
                    ORDER BY p.code ASC, p.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(p) FROM Product p
                    WHERE (:query IS NULL
                           OR LOWER(p.code) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:categoryId IS NULL OR p.category.id = :categoryId)
                      AND (:status IS NULL OR p.status = :status)
                      AND (:alertLevel IS NULL
                           OR (:alertLevel = 'OUT_OF_STOCK' AND p.stockQuantity = 0)
                           OR (:alertLevel = 'LOW_STOCK' AND p.stockQuantity >= 1 AND p.stockQuantity <= 10)
                           OR (:alertLevel = 'NORMAL' AND p.stockQuantity > 10)
                           OR (:alertLevel = 'ANOMALY' AND p.stockQuantity < 0))
                    """
    )
    Page<Product> search(
            @Param("query") String query,
            @Param("categoryId") Long categoryId,
            @Param("status") String status,
            @Param("alertLevel") String alertLevel,
            Pageable pageable
    );
}
