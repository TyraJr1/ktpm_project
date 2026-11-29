package com.ktpm.salesmanagement.common;

import com.ktpm.salesmanagement.entity.AuditLog;
import com.ktpm.salesmanagement.entity.OperationRequest;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.repository.AuditLogRepository;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final OperationRequestRepository operationRequestRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public AuditLogService(
            AuditLogRepository auditLogRepository,
            OperationRequestRepository operationRequestRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper
    ) {
        this.auditLogRepository = auditLogRepository;
        this.operationRequestRepository = operationRequestRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    public void record(
            String operationRequestId,
            Long actorId,
            String action,
            String entityType,
            String entityId,
            String result,
            Object details
    ) {
        OperationRequest op = operationRequestRepository.getReferenceById(operationRequestId);
        User actor = userRepository.getReferenceById(actorId);
        AuditLog log = new AuditLog();
        log.setOperationRequest(op);
        log.setActor(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setResult(result);
        log.setDetails(serializeJson(details));
        log.setCreatedAt(VietnamTime.nowUtc());
        auditLogRepository.save(log);
    }

    private String serializeJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return null;
        }
    }
}
