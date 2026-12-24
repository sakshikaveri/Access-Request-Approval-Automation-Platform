package com.example.access_management.service;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.entity.AuditLog;
import com.example.access_management.entity.User;
import com.example.access_management.repository.AccessRequestRepository;
import com.example.access_management.repository.AuditLogRepository;
import com.example.access_management.repository.UserRepository;
import com.example.access_management.entity.ApprovalStage;
import com.example.access_management.entity.ActivityEvent;
import com.example.access_management.entity.Notification;
import com.example.access_management.entity.WorkflowRule;
import com.example.access_management.entity.WorkflowStage;
import com.example.access_management.repository.ApprovalStageRepository;
import com.example.access_management.repository.ActivityEventRepository;
import com.example.access_management.repository.NotificationRepository;
import com.example.access_management.repository.WorkflowRuleRepository;
import com.example.access_management.repository.WorkflowStageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class AccessRequestService {

    private final AccessRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    @Autowired private WorkflowRuleRepository workflowRuleRepository;
    @Autowired private WorkflowStageRepository workflowStageRepository;
    @Autowired private ApprovalStageRepository approvalStageRepository;
    @Autowired private ActivityEventRepository activityEventRepository;
    @Autowired private NotificationRepository notificationRepository;

    public AccessRequestService(AccessRequestRepository requestRepository,
                                 UserRepository userRepository,
                                 AuditLogRepository auditLogRepository) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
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
        if (activityEventRepository != null) {
            activityEventRepository.save(new ActivityEvent(saved, "SUBMITTED", requesterEmail, null, null,
                    "Requested " + resourceType + " access"));
        }
        createStages(saved);

        return saved;
    }

    private void createStages(AccessRequest saved) {
        if (workflowRuleRepository == null || workflowStageRepository == null || approvalStageRepository == null) return;
        String department = saved.getRequester().getDepartment();
        if (department == null) department = "GENERAL";
        WorkflowRule rule = workflowRuleRepository
                .findByResourceTypeAndDepartmentAndActiveTrue(saved.getResourceType(), department)
                .orElseGet(() -> workflowRuleRepository
                        .findByResourceTypeAndDepartmentAndActiveTrue(saved.getResourceType(), "GENERAL").orElse(null));
        if (rule == null) rule = workflowRuleRepository.findByResourceTypeAndDepartment(saved.getResourceType(), "GENERAL").orElse(null);
        if (rule == null) return;

        List<WorkflowStage> templates = workflowStageRepository.findByRuleOrderByStageOrderAsc(rule);
        for (WorkflowStage template : templates) {
            ApprovalStage stage = new ApprovalStage();
            stage.setRequest(saved);
            stage.setStageOrder(template.getStageOrder());
            stage.setName(template.getName());
            stage.setAssignedApprover(template.getApprover());
            stage.setBackupApprover(template.getBackupApprover());
            stage.setDeadline(LocalDateTime.now().plusHours(template.getSlaHours()));
            stage.setStatus(template.getStageOrder() == 1 ? ApprovalStage.StageStatus.PENDING : ApprovalStage.StageStatus.PENDING);
            ApprovalStage persisted = approvalStageRepository.save(stage);
            if (activityEventRepository != null) {
                activityEventRepository.save(new ActivityEvent(saved, "ASSIGNED", template.getApprover().getEmail(),
                        template.getStageOrder(), template.getName(), "Assigned to " + template.getApprover().getName()));
            }
            if (template.getStageOrder() == 1) {
                notify(template.getApprover(), "Approval required",
                        "Request #" + saved.getId() + " requires your review", saved.getId());
            }
        }
    }

    private void notify(User recipient, String title, String message, Long requestId) {
        if (notificationRepository == null || recipient == null) return;
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRequestId(requestId);
        notificationRepository.save(notification);
    }

    public List<AccessRequest> findMine(String requesterEmail) {
        User requester = userRepository.findByEmailIgnoreCase(requesterEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + requesterEmail));
        return requestRepository.findByRequester(requester);
    }

    public List<AccessRequest> findPending() {
        return requestRepository.findByStatus(AccessRequest.RequestStatus.PENDING);
    }

    @Transactional
    public AccessRequest approve(Long requestId, String approverEmail, String note) {
        return decide(requestId, approverEmail, note, AccessRequest.RequestStatus.APPROVED);
    }

    @Transactional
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

        if (approvalStageRepository != null) {
            List<ApprovalStage> stages = approvalStageRepository.findByRequestOrderByStageOrderAsc(request);
            ApprovalStage current = stages.stream()
                    .filter(stage -> stage.getStatus() == ApprovalStage.StageStatus.PENDING)
                    .sorted((a, b) -> Integer.compare(a.getStageOrder(), b.getStageOrder()))
                    .findFirst().orElse(null);
            if (current == null) throw new IllegalStateException("No pending approval stage");
            boolean authorized = current.getAssignedApprover().getEmail().equalsIgnoreCase(approverEmail)
                    || (current.getBackupApprover() != null && current.getBackupApprover().getEmail().equalsIgnoreCase(approverEmail));
            if (!authorized) throw new org.springframework.security.access.AccessDeniedException("User is not the assigned approver or backup");

            LocalDateTime now = LocalDateTime.now();
            current.setStatus(newStatus == AccessRequest.RequestStatus.APPROVED
                    ? ApprovalStage.StageStatus.APPROVED : ApprovalStage.StageStatus.REJECTED);
            current.setDecidedAt(now);
            current.setDecidedBy(approver);
            current.setDecisionNote(note);
            approvalStageRepository.save(current);
            if (activityEventRepository != null) {
                activityEventRepository.save(new ActivityEvent(request,
                        newStatus == AccessRequest.RequestStatus.APPROVED ? "APPROVED" : "REJECTED",
                        approverEmail, current.getStageOrder(), current.getName(), note));
            }

            if (newStatus == AccessRequest.RequestStatus.REJECTED) {
                request.setStatus(AccessRequest.RequestStatus.REJECTED);
            } else {
                ApprovalStage next = stages.stream()
                        .filter(stage -> stage.getStageOrder() > current.getStageOrder())
                        .sorted((a, b) -> Integer.compare(a.getStageOrder(), b.getStageOrder()))
                        .findFirst().orElse(null);
                if (next == null) {
                    request.setStatus(AccessRequest.RequestStatus.APPROVED);
                } else {
                    notify(next.getAssignedApprover(), "Approval required",
                            "Request #" + requestId + " has reached your stage", requestId);
                }
            }
        } else {
            request.setStatus(newStatus);
        }
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(approver);
        request.setDecisionNote(note);
        AccessRequest saved = requestRepository.save(request);
        notify(request.getRequester(), newStatus == AccessRequest.RequestStatus.APPROVED
                ? "Request approved" : "Request rejected",
                "Request #" + requestId + " was " + newStatus.toString().toLowerCase(), requestId);
        auditLogRepository.save(new AuditLog("REQUEST_" + newStatus, approverEmail, requestId, note == null ? "" : note));
        return saved;
    }
}
