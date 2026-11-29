package com.ktpm.salesmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "operation_requests")
public class OperationRequest {

    @Id
    @Column(name = "id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "operation_type", nullable = false, length = 50)
    private String operationType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false, foreignKey = @ForeignKey(name = "fk_operation_requests_actor"))
    private User actor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_request_id", nullable = true, foreignKey = @ForeignKey(name = "fk_operation_requests_sale_request"))
    private SaleRequest saleRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id", nullable = true, foreignKey = @ForeignKey(name = "fk_operation_requests_receipt"))
    private PurchaseReceipt receipt;

    @Column(name = "payload_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String payloadHash;

    @Column(name = "request_payload", columnDefinition = "json")
    private String requestPayload;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "result_payload", columnDefinition = "json")
    private String resultPayload;

    @Column(name = "error_code", length = 50)
    private String errorCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public OperationRequest() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public User getActor() { return actor; }
    public void setActor(User actor) { this.actor = actor; }
    public SaleRequest getSaleRequest() { return saleRequest; }
    public void setSaleRequest(SaleRequest saleRequest) { this.saleRequest = saleRequest; }
    public PurchaseReceipt getReceipt() { return receipt; }
    public void setReceipt(PurchaseReceipt receipt) { this.receipt = receipt; }
    public String getPayloadHash() { return payloadHash; }
    public void setPayloadHash(String payloadHash) { this.payloadHash = payloadHash; }
    public String getRequestPayload() { return requestPayload; }
    public void setRequestPayload(String requestPayload) { this.requestPayload = requestPayload; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getResultPayload() { return resultPayload; }
    public void setResultPayload(String resultPayload) { this.resultPayload = resultPayload; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
