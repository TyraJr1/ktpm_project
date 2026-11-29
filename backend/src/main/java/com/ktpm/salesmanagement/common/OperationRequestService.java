package com.ktpm.salesmanagement.common;

import com.ktpm.salesmanagement.entity.OperationRequest;
import com.ktpm.salesmanagement.entity.PurchaseReceipt;
import com.ktpm.salesmanagement.entity.SaleRequest;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.SaleRequestRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

@Service
public class OperationRequestService {

    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_SUCCEEDED = "SUCCEEDED";
    public static final String STATUS_FAILED_NO_COMMIT = "FAILED_NO_COMMIT";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    private final OperationRequestRepository operationRequestRepository;
    private final UserRepository userRepository;
    private final SaleRequestRepository saleRequestRepository;
    private final PurchaseReceiptRepository purchaseReceiptRepository;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate requiresNewTx;

    public OperationRequestService(
            OperationRequestRepository operationRequestRepository,
            UserRepository userRepository,
            SaleRequestRepository saleRequestRepository,
            PurchaseReceiptRepository purchaseReceiptRepository,
            AuditLogService auditLogService,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager
    ) {
        this.operationRequestRepository = operationRequestRepository;
        this.userRepository = userRepository;
        this.saleRequestRepository = saleRequestRepository;
        this.purchaseReceiptRepository = purchaseReceiptRepository;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public record AcquireResult(String operationRequestId, boolean alreadySucceeded, String cachedResultJson) {
        public <T> T readResult(ObjectMapper mapper, Class<T> type) {
            if (cachedResultJson == null) {
                return null;
            }
            try {
                return mapper.readValue(cachedResultJson, type);
            } catch (Exception e) {
                throw new IllegalStateException("Cannot deserialize cached operation result", e);
            }
        }
    }

    public AcquireResult acquire(
            String rawOperationRequestId,
            String operationType,
            Long actorId,
            Long saleRequestId,
            Long receiptId,
            Object sanitizedRequestPayload
    ) {
        String opId = resolveOperationId(rawOperationRequestId);
        String requestJson = toJson(sanitizedRequestPayload);
        String payloadHash = sha256Hex(operationType + "|" + (requestJson == null ? "" : requestJson));

        return requiresNewTx.execute(status -> {
            Optional<OperationRequest> existingOpt = operationRequestRepository.findByIdForUpdate(opId);
            Instant now = VietnamTime.nowUtc();

            if (existingOpt.isEmpty()) {
                OperationRequest op = new OperationRequest();
                op.setId(opId);
                op.setOperationType(operationType);
                op.setActor(userRepository.getReferenceById(actorId));
                op.setSaleRequest(saleRequestId == null ? null : saleRequestRepository.getReferenceById(saleRequestId));
                op.setReceipt(receiptId == null ? null : purchaseReceiptRepository.getReferenceById(receiptId));
                op.setPayloadHash(payloadHash);
                op.setRequestPayload(requestJson);
                op.setStatus(STATUS_PROCESSING);
                op.setCreatedAt(now);
                op.setUpdatedAt(now);
                operationRequestRepository.saveAndFlush(op);
                return new AcquireResult(opId, false, null);
            }

            OperationRequest existing = existingOpt.get();
            if (!Objects.equals(existing.getOperationType(), operationType)) {
                throw new ConflictException("OPERATION_TYPE_MISMATCH",
                        "Mã nhận diện yêu cầu đã được sử dụng cho loại thao tác khác.");
            }
            if (!Objects.equals(existing.getPayloadHash(), payloadHash)) {
                throw new ConflictException("OPERATION_PAYLOAD_MISMATCH",
                        "Mã nhận diện yêu cầu đã tồn tại với nội dung khác. Vui lòng tạo mã yêu cầu mới sau khi đối soát.");
            }
            if (STATUS_SUCCEEDED.equals(existing.getStatus())) {
                return new AcquireResult(opId, true, existing.getResultPayload());
            }
            if (STATUS_PROCESSING.equals(existing.getStatus()) || STATUS_UNKNOWN.equals(existing.getStatus())) {
                throw new ConflictException("OPERATION_IN_PROGRESS",
                        "Yêu cầu này đang được xử lý hoặc chưa rõ kết quả. Vui lòng tra cứu kết quả trước khi thực hiện lại.");
            }
            if (STATUS_FAILED_NO_COMMIT.equals(existing.getStatus())) {
                if (!Objects.equals(existing.getActor().getId(), actorId)) {
                    throw new ConflictException("OPERATION_ACTOR_MISMATCH",
                            "Mã yêu cầu thuộc nhân viên khác, không thể thử lại.");
                }
                int updated = operationRequestRepository.transitionFailedToProcessing(opId, actorId, now);
                if (updated != 1) {
                    throw new ConflictException("OPERATION_IN_PROGRESS",
                            "Không thể tiếp nhận lại mã yêu cầu ở trạng thái hiện tại.");
                }
                return new AcquireResult(opId, false, null);
            }
            throw new ConflictException("OPERATION_STATE_INVALID", "Trạng thái yêu cầu không hợp lệ.");
        });
    }

    public void markSucceededInCurrentTransaction(
            String opId,
            Long saleRequestId,
            Long receiptId,
            Object sanitizedResult
    ) {
        OperationRequest op = operationRequestRepository.findByIdForUpdate(opId)
                .orElseThrow(() -> new IllegalStateException("OperationRequest missing: " + opId));
        Instant now = VietnamTime.nowUtc();
        if (saleRequestId != null && op.getSaleRequest() == null) {
            op.setSaleRequest(saleRequestRepository.getReferenceById(saleRequestId));
        }
        if (receiptId != null && op.getReceipt() == null) {
            op.setReceipt(purchaseReceiptRepository.getReferenceById(receiptId));
        }
        op.setStatus(STATUS_SUCCEEDED);
        op.setErrorCode(null);
        op.setResultPayload(toJson(sanitizedResult));
        op.setUpdatedAt(now);
        op.setCompletedAt(now);
        operationRequestRepository.save(op);
    }

    public void markFailedNoCommit(
            String opId,
            Long actorId,
            String errorCode,
            String message,
            Long saleRequestIdForReconciliation
    ) {
        if (opId == null) {
            return;
        }
        requiresNewTx.executeWithoutResult(status -> {
            Optional<OperationRequest> opt = operationRequestRepository.findByIdForUpdate(opId);
            if (opt.isEmpty()) {
                return;
            }
            OperationRequest op = opt.get();
            if (!Objects.equals(op.getActor().getId(), actorId) || !STATUS_PROCESSING.equals(op.getStatus())) {
                return;
            }
            Instant now = VietnamTime.nowUtc();
            op.setStatus(STATUS_FAILED_NO_COMMIT);
            op.setErrorCode(errorCode == null ? "BUSINESS_ERROR" : errorCode);
            op.setResultPayload(toJson(Map.of("errorCode", op.getErrorCode(), "message", message == null ? "" : message)));
            op.setUpdatedAt(now);
            op.setCompletedAt(now);
            operationRequestRepository.save(op);

            if (saleRequestIdForReconciliation != null) {
                saleRequestRepository.findById(saleRequestIdForReconciliation).ifPresent(sr -> {
                    if ("CHOT".equals(sr.getSaleStatus()) || "DANG_XU_LY".equals(sr.getSaleStatus())) {
                        sr.setSaleStatus("CHO_DOI_SOAT");
                        sr.setRowVersion(sr.getRowVersion() + 1);
                        sr.setUpdatedAt(now);
                        saleRequestRepository.save(sr);
                    }
                });
            }

            auditLogService.record(
                    opId,
                    actorId,
                    op.getOperationType(),
                    saleRequestIdForReconciliation != null ? "SALE_REQUEST" : "OPERATION",
                    saleRequestIdForReconciliation != null ? String.valueOf(saleRequestIdForReconciliation) : opId,
                    STATUS_FAILED_NO_COMMIT,
                    Map.of("errorCode", op.getErrorCode(), "message", message == null ? "" : message)
            );
        });
    }

    public <T> T deserializeResult(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot deserialize result payload", e);
        }
    }

    public String resolveOperationId(String raw) {
        if (raw == null || raw.isBlank()) {
            return UUID.randomUUID().toString();
        }
        String trimmed = raw.trim();
        try {
            return UUID.fromString(trimmed).toString();
        } catch (IllegalArgumentException exception) {
            throw new com.ktpm.salesmanagement.exception.BusinessRuleException(
                    "Mã nhận diện yêu cầu phải đúng định dạng UUID.");
        }
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot serialize JSON payload", exception);
        }
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot compute SHA-256", exception);
        }
    }
}
