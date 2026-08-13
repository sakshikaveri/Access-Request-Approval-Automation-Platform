package com.example.access_management.service;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.entity.AuditLog;
import com.example.access_management.entity.User;
import com.example.access_management.repository.AccessRequestRepository;
import com.example.access_management.repository.AuditLogRepository;
import com.example.access_management.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class AccessRequestService {

    private final AccessRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public AccessRequestService(AccessRequestRepository requestRepository,
                                 UserRepository userRepository,
                                 AuditLogRepository auditLogRepository) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public AccessRequest submit(String requesterEmail,
                                 AccessRequest.ResourceType resourceType,
                                 String resourceName,
                                 String justification) {

        User requester = userRepository.findByEmailIgnoreCase(requesterEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + requesterEmail));

        AccessRequest request = new AccessRequest();
        request.setRequester(requester);
        request.setResourceType(resourceType);
        request.setResourceName(resourceName);
        request.setJustification(justification);
        request.setStatus(AccessRequest.RequestStatus.PENDING);
        request.setRequestedAt(LocalDateTime.now());

        AccessRequest saved = requestRepository.save(request);

        auditLogRepository.save(new AuditLog(
                "REQUEST_CREATED", requesterEmail, saved.getId(),
                "Requested " + resourceType + " access to " + resourceName));

        return saved;
    }

    public List<AccessRequest> findMine(String requesterEmail) {
        User requester = userRepository.findByEmailIgnoreCase(requesterEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + requesterEmail));
        return requestRepository.findByRequester(requester);
    }

    public List<AccessRequest> findPending() {
        return requestRepository.findByStatus(AccessRequest.RequestStatus.PENDING);
    }

    public AccessRequest approve(Long requestId, String approverEmail, String note) {
        return decide(requestId, approverEmail, note, AccessRequest.RequestStatus.APPROVED);
    }

    public AccessRequest reject(Long requestId, String approverEmail, String note) {
        return decide(requestId, approverEmail, note, AccessRequest.RequestStatus.REJECTED);
    }

    private AccessRequest decide(Long requestId, String approverEmail, String note,
                                  AccessRequest.RequestStatus newStatus) {

        AccessRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Request not found: " + requestId));

        if (request.getStatus() != AccessRequest.RequestStatus.PENDING) {
            throw new IllegalStateException(
                    "Request " + requestId + " is already " + request.getStatus() + " and cannot be re-decided");
        }

        User approver = userRepository.findByEmailIgnoreCase(approverEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + approverEmail));

        request.setStatus(newStatus);
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(approver);
        request.setDecisionNote(note);

        AccessRequest saved = requestRepository.save(request);

        auditLogRepository.save(new AuditLog(
                "REQUEST_" + newStatus, approverEmail, requestId,
                note == null ? "" : note));

        return saved;
    }
}
