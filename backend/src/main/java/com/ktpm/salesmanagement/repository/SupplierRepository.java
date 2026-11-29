package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.Supplier;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    Optional<Supplier> findByCodeIgnoreCase(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Supplier s WHERE s.id = :id")
    Optional<Supplier> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT s FROM Supplier s
            WHERE (:query IS NULL
                   OR LOWER(s.code) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')))
              AND (:status IS NULL OR s.status = :status)
            ORDER BY s.name ASC, s.id ASC
            """)
    Page<Supplier> search(
            @Param("query") String query,
            @Param("status") String status,
            Pageable pageable
    );
}
