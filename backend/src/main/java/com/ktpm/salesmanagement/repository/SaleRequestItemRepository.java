package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.SaleRequestItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SaleRequestItemRepository extends JpaRepository<SaleRequestItem, Long> {

    @Query("SELECT i FROM SaleRequestItem i WHERE i.saleRequest.id = :saleRequestId ORDER BY i.product.id ASC")
    List<SaleRequestItem> findBySaleRequest_IdOrderByProduct_IdAsc(@Param("saleRequestId") Long saleRequestId);

    boolean existsByProduct_Id(Long productId);
}
