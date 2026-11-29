package com.ktpm.salesmanagement.repository;

import com.ktpm.salesmanagement.entity.PurchaseReceiptItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseReceiptItemRepository extends JpaRepository<PurchaseReceiptItem, Long> {

    @Query("SELECT i FROM PurchaseReceiptItem i WHERE i.receipt.id = :receiptId ORDER BY i.product.id ASC")
    List<PurchaseReceiptItem> findByReceipt_IdOrderByProduct_IdAsc(@Param("receiptId") Long receiptId);

    @Modifying
    @Query("DELETE FROM PurchaseReceiptItem i WHERE i.receipt.id = :receiptId")
    void deleteByReceipt_Id(@Param("receiptId") Long receiptId);

    boolean existsByProduct_Id(Long productId);
}
