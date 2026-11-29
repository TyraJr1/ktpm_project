package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.Customer;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByNormalizedPhone(String normalizedPhone);

    boolean existsByNormalizedPhone(String normalizedPhone);

    boolean existsByNormalizedPhoneAndIdNot(String normalizedPhone, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Customer c WHERE c.id = :id")
    Optional<Customer> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT c FROM Customer c
            WHERE (:query IS NULL
                   OR LOWER(c.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR (c.phone IS NOT NULL AND c.phone LIKE CONCAT('%', :query, '%'))
                   OR (c.normalizedPhone IS NOT NULL AND c.normalizedPhone LIKE CONCAT('%', :query, '%')))
            ORDER BY c.fullName ASC, c.id ASC
            """)
    Page<Customer> search(@Param("query") String query, Pageable pageable);
}
