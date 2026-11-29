package com.ktpm.salesmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "stock_movements", uniqueConstraints = {
        @UniqueConstraint(name = "uq_stock_movements_op_product", columnNames = {"operation_request_id", "product_id"}),
        @UniqueConstraint(name = "uq_stock_movements_product_version", columnNames = {"product_id", "stock_version_after"}),
        @UniqueConstraint(name = "uq_stock_movements_receipt_item", columnNames = "receipt_item_id"),
        @UniqueConstraint(name = "uq_stock_movements_order_item", columnNames = "order_item_id")
})
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_stock_movements_product"))
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_request_id", nullable = false, foreignKey = @ForeignKey(name = "fk_stock_movements_operation"))
    private OperationRequest operationRequest;

    @Column(name = "movement_type", nullable = false, length = 20)
    private String movementType;

    @Column(name = "stock_before", nullable = false)
    private Integer stockBefore;

    @Column(name = "quantity_change", nullable = false)
    private Integer quantityChange;

    @Column(name = "stock_after", nullable = false)
    private Integer stockAfter;

    @Column(name = "stock_version_after", nullable = false)
    private Long stockVersionAfter;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_item_id", nullable = true, foreignKey = @ForeignKey(name = "fk_stock_movements_receipt_item"))
    private PurchaseReceiptItem receiptItem;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id", nullable = true, foreignKey = @ForeignKey(name = "fk_stock_movements_order_item"))
    private OrderItem orderItem;

    @Column(name = "reason", length = 500)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "performed_by", nullable = false, foreignKey = @ForeignKey(name = "fk_stock_movements_performed_by"))
    private User performedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public StockMovement() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public OperationRequest getOperationRequest() { return operationRequest; }
    public void setOperationRequest(OperationRequest operationRequest) { this.operationRequest = operationRequest; }
    public String getMovementType() { return movementType; }
    public void setMovementType(String movementType) { this.movementType = movementType; }
    public Integer getStockBefore() { return stockBefore; }
    public void setStockBefore(Integer stockBefore) { this.stockBefore = stockBefore; }
    public Integer getQuantityChange() { return quantityChange; }
    public void setQuantityChange(Integer quantityChange) { this.quantityChange = quantityChange; }
    public Integer getStockAfter() { return stockAfter; }
    public void setStockAfter(Integer stockAfter) { this.stockAfter = stockAfter; }
    public Long getStockVersionAfter() { return stockVersionAfter; }
    public void setStockVersionAfter(Long stockVersionAfter) { this.stockVersionAfter = stockVersionAfter; }
    public PurchaseReceiptItem getReceiptItem() { return receiptItem; }
    public void setReceiptItem(PurchaseReceiptItem receiptItem) { this.receiptItem = receiptItem; }
    public OrderItem getOrderItem() { return orderItem; }
    public void setOrderItem(OrderItem orderItem) { this.orderItem = orderItem; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public User getPerformedBy() { return performedBy; }
    public void setPerformedBy(User performedBy) { this.performedBy = performedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
