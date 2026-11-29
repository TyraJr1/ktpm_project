package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.Category;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByNameIgnoreCase(String name);

    List<Category> findAllByStatusOrderByNameAscIdAsc(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Category c WHERE c.id = :id")
    Optional<Category> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT c FROM Category c
            WHERE (:query IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')))
              AND (:status IS NULL OR c.status = :status)
            ORDER BY c.name ASC, c.id ASC
            """)
    Page<Category> search(
            @Param("query") String query,
            @Param("status") String status,
            Pageable pageable
    );
}
