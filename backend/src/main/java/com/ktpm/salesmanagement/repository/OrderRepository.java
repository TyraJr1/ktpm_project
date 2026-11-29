package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.Order;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findBySaleRequest_Id(Long saleRequestId);

    @Query("SELECT o FROM Order o LEFT JOIN FETCH o.customer JOIN FETCH o.seller JOIN FETCH o.saleRequest WHERE o.id = :id")
    Optional<Order> findDetailById(@Param("id") Long id);

    boolean existsByOrderCodeIgnoreCase(String orderCode);

    boolean existsBySeller_Id(Long sellerId);

    @Query(
            value = "SELECT o FROM Order o JOIN FETCH o.seller LEFT JOIN FETCH o.customer WHERE o.customer.id = :customerId ORDER BY o.createdAt DESC, o.id DESC",
            countQuery = "SELECT COUNT(o) FROM Order o WHERE o.customer.id = :customerId"
    )
    Page<Order> findByCustomer_IdOrderByCreatedAtDescIdDesc(@Param("customerId") Long customerId, Pageable pageable);
}
