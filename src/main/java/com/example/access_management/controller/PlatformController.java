package com.example.access_management.controller;

import com.example.access_management.entity.*;
import com.example.access_management.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class PlatformController {
    private final AccessRequestRepository requests;
    private final ApprovalStageRepository stages;
    private final ActivityEventRepository events;
    private final NotificationRepository notifications;
    private final AuditLogRepository auditLogs;
    private final WorkflowRuleRepository rules;
    private final WorkflowStageRepository ruleStages;
    private final UserRepository users;

    public PlatformController(AccessRequestRepository requests, ApprovalStageRepository stages,
                              ActivityEventRepository events, NotificationRepository notifications,
                              AuditLogRepository auditLogs, WorkflowRuleRepository rules,
                              WorkflowStageRepository ruleStages, UserRepository users) {
        this.requests = requests; this.stages = stages; this.events = events;
        this.notifications = notifications; this.auditLogs = auditLogs;
        this.rules = rules; this.ruleStages = ruleStages; this.users = users;
    }

    @GetMapping("/requests/{id}")
    public ResponseEntity<?> details(@PathVariable Long id) {
        AccessRequest request = requests.findById(id).orElseThrow(() -> new NoSuchElementException("Request not found"));
        List<ApprovalStage> approvalStages = stages.findByRequestOrderByStageOrderAsc(request);
        ApprovalStage current = approvalStages.stream()
                .filter(s -> s.getStatus() == ApprovalStage.StageStatus.PENDING)
                .sorted(Comparator.comparing(ApprovalStage::getStageOrder)).findFirst().orElse(null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", request.getId());
        result.put("resourceType", request.getResourceType());
        result.put("resourceName", request.getResourceName());
        result.put("justification", request.getJustification());
        result.put("status", request.getStatus());
        result.put("requestedAt", request.getRequestedAt());
        result.put("decidedAt", request.getDecidedAt());
        result.put("requester", Map.of("name", request.getRequester().getName(), "email", request.getRequester().getEmail()));
        result.put("currentStage", current == null ? null : Map.of(
                "name", current.getName(), "order", current.getStageOrder(),
                "assignedApprover", current.getAssignedApprover().getName(),
                "backupApprover", current.getBackupApprover() == null ? "" : current.getBackupApprover().getName(),
                "deadline", current.getDeadline(), "escalated", current.isEscalated()));
        result.put("stages", approvalStages.stream().map(s -> Map.of(
                "id", s.getId(), "name", s.getName(), "order", s.getStageOrder(),
                "status", s.getStatus(), "assignedApprover", s.getAssignedApprover().getName(),
                "backupApprover", s.getBackupApprover() == null ? "" : s.getBackupApprover().getName(),
                "deadline", s.getDeadline(), "decidedAt", s.getDecidedAt() == null ? "" : s.getDecidedAt(),
                "escalated", s.isEscalated())).toList());
        result.put("timeline", events.findByRequestOrderByTimestampAsc(request).stream().map(e -> Map.of(
                "type", e.getType(), "actor", e.getActorEmail(),
                "timestamp", e.getTimestamp(), "stage", e.getStageName() == null ? "" : e.getStageName(),
                "remarks", e.getRemarks() == null ? "" : e.getRemarks())).toList());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/requests/queue")
    public ResponseEntity<?> queue(Authentication auth) {
        User user = users.findByEmailIgnoreCase(auth.getName()).orElseThrow();
        List<Map<String, Object>> queue = new ArrayList<>();
        for (ApprovalStage stage : stages.findAll()) {
            if (stage.getStatus() != ApprovalStage.StageStatus.PENDING) continue;
            if (!stage.getAssignedApprover().getId().equals(user.getId())
                    && (stage.getBackupApprover() == null || !stage.getBackupApprover().getId().equals(user.getId()))) continue;
            // Only the earliest pending stage is active.
            int first = stages.findByRequestOrderByStageOrderAsc(stage.getRequest()).stream()
                    .filter(s -> s.getStatus() == ApprovalStage.StageStatus.PENDING)
                    .mapToInt(ApprovalStage::getStageOrder).min().orElse(Integer.MAX_VALUE);
            if (stage.getStageOrder() != first) continue;
            AccessRequest r = stage.getRequest();
            queue.add(Map.of("id", r.getId(), "resourceType", r.getResourceType(),
                    "resourceName", r.getResourceName(), "justification", r.getJustification(),
                    "status", r.getStatus(), "requestedAt", r.getRequestedAt(),
                    "requester", r.getRequester().getName(), "stage", stage.getName(),
                    "deadline", stage.getDeadline(), "escalated", stage.isEscalated()));
        }
        return ResponseEntity.ok(queue);
    }

    @GetMapping("/dashboard")
    public ResponseEntity<?> dashboard(Authentication auth) {
        User user = users.findByEmailIgnoreCase(auth.getName()).orElseThrow();
        List<AccessRequest> mine = requests.findByRequester(user);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", mine.size());
        stats.put("pending", mine.stream().filter(r -> r.getStatus() == AccessRequest.RequestStatus.PENDING).count());
        stats.put("approved", mine.stream().filter(r -> r.getStatus() == AccessRequest.RequestStatus.APPROVED).count());
        stats.put("rejected", mine.stream().filter(r -> r.getStatus() == AccessRequest.RequestStatus.REJECTED).count());
        stats.put("recent", mine.stream()
                .sorted(Comparator.comparing(AccessRequest::getRequestedAt).reversed())
                .limit(5).map(r -> Map.of("id", r.getId(), "resourceType", r.getResourceType(),
                        "resourceName", r.getResourceName(), "status", r.getStatus(),
                        "requestedAt", r.getRequestedAt())).toList());
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/admin/dashboard")
    public ResponseEntity<?> adminDashboard() {
        List<AccessRequest> all = requests.findAll();
        long total = all.size();
        long pending = all.stream().filter(r -> r.getStatus() == AccessRequest.RequestStatus.PENDING).count();
        long approved = all.stream().filter(r -> r.getStatus() == AccessRequest.RequestStatus.APPROVED).count();
        long rejected = all.stream().filter(r -> r.getStatus() == AccessRequest.RequestStatus.REJECTED).count();
        List<ApprovalStage> completed = stages.findAll().stream()
                .filter(s -> s.getStatus() != ApprovalStage.StageStatus.PENDING).toList();
        double averageHours = completed.stream()
                .filter(s -> s.getDecidedAt() != null)
                .mapToDouble(s -> Duration.between(s.getRequest().getRequestedAt(), s.getDecidedAt()).toMinutes() / 60.0)
                .average().orElse(0);
        long compliantStages = completed.stream()
                .filter(s -> s.getDeadline() == null || s.getDecidedAt() == null || !s.getDecidedAt().isAfter(s.getDeadline())).count();
        double compliance = completed.isEmpty() ? 100.0 : compliantStages * 100.0 / completed.size();
        Map<AccessRequest.ResourceType, Long> distribution = all.stream()
                .collect(Collectors.groupingBy(AccessRequest::getResourceType, Collectors.counting()));
        long overdue = stages.findAll().stream()
                .filter(s -> s.getStatus() == ApprovalStage.StageStatus.PENDING
                        && s.getDeadline() != null && s.getDeadline().isBefore(LocalDateTime.now())).count();
        Map<String, Long> bottlenecks = stages.findAll().stream()
                .filter(s -> s.getStatus() == ApprovalStage.StageStatus.PENDING)
                .collect(Collectors.groupingBy(ApprovalStage::getName, Collectors.counting()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total); result.put("pending", pending); result.put("approved", approved); result.put("rejected", rejected);
        result.put("averageDecisionHours", Math.round(averageHours * 10.0) / 10.0);
        result.put("slaCompliance", Math.round(compliance * 10.0) / 10.0);
        result.put("distribution", distribution.entrySet().stream().map(e -> Map.of("name", e.getKey().toString(), "value", e.getValue())).toList());
        result.put("overdue", overdue); result.put("bottlenecks", bottlenecks.entrySet().stream()
                .map(e -> Map.of("name", e.getKey(), "value", e.getValue())).toList());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/notifications")
    public ResponseEntity<?> notifications(Authentication auth) {
        User user = users.findByEmailIgnoreCase(auth.getName()).orElseThrow();
        return ResponseEntity.ok(notifications.findByRecipientOrderByCreatedAtDesc(user).stream()
                .map(n -> Map.of("id", n.getId(), "title", n.getTitle(), "message", n.getMessage(),
                        "read", n.isReadFlag(), "requestId", n.getRequestId() == null ? 0 : n.getRequestId(),
                        "createdAt", n.getCreatedAt())).toList());
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id, Authentication auth) {
        Notification notification = notifications.findById(id).orElseThrow();
        if (!notification.getRecipient().getEmail().equalsIgnoreCase(auth.getName())) {
            throw new org.springframework.security.access.AccessDeniedException("Not your notification");
        }
        notification.setReadFlag(true);
        notifications.save(notification);
        return ResponseEntity.ok(Map.of("read", true));
    }

    @GetMapping("/admin/audit")
    public ResponseEntity<?> audit() {
        return ResponseEntity.ok(auditLogs.findAll().stream()
                .sorted(Comparator.comparing(AuditLog::getTimestamp).reversed())
                .map(a -> Map.of("id", a.getId(), "action", a.getAction(), "actor", a.getPerformedByEmail(),
                        "requestId", a.getTargetRequestId() == null ? 0 : a.getTargetRequestId(),
                        "timestamp", a.getTimestamp(), "details", a.getDetails() == null ? "" : a.getDetails())).toList());
    }

    @GetMapping("/admin/workflows")
    public ResponseEntity<?> workflows() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (WorkflowRule rule : rules.findAll()) {
            result.add(Map.of("id", rule.getId(), "resourceType", rule.getResourceType(),
                    "department", rule.getDepartment(), "active", rule.isActive(),
                    "stages", ruleStages.findByRuleOrderByStageOrderAsc(rule).stream()
                            .map(s -> Map.of("id", s.getId(), "order", s.getStageOrder(), "name", s.getName(),
                                    "approver", s.getApprover().getEmail(),
                                    "backupApprover", s.getBackupApprover() == null ? "" : s.getBackupApprover().getEmail(),
                                    "slaHours", s.getSlaHours())).toList()));
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/admin/workflows")
    public ResponseEntity<?> createWorkflow(@RequestBody Map<String, Object> body) {
        AccessRequest.ResourceType resourceType = AccessRequest.ResourceType.valueOf(body.get("resourceType").toString().toUpperCase());
        String department = body.getOrDefault("department", "GENERAL").toString();
        WorkflowRule rule = rules.findByResourceTypeAndDepartment(resourceType, department).orElse(new WorkflowRule());
        rule.setResourceType(resourceType);
        rule.setDepartment(department);
        rule.setActive(true);
        rule.setUpdatedAt(LocalDateTime.now());
        rule = rules.save(rule);
        Object rawStages = body.get("stages");
        if (rawStages instanceof List<?> stageList) {
            ruleStages.findByRuleOrderByStageOrderAsc(rule).forEach(ruleStages::delete);
            int order = 1;
            for (Object item : stageList) {
                @SuppressWarnings("unchecked")
                Map<String, Object> stageBody = (Map<String, Object>) item;
                User approver = users.findByEmailIgnoreCase(stageBody.get("approver").toString()).orElseThrow();
                WorkflowStage stage = new WorkflowStage();
                stage.setRule(rule);
                stage.setStageOrder(order++);
                stage.setName(stageBody.getOrDefault("name", "Approval").toString());
                stage.setApprover(approver);
                if (stageBody.get("backupApprover") != null && !stageBody.get("backupApprover").toString().isBlank()) {
                    users.findByEmailIgnoreCase(stageBody.get("backupApprover").toString())
                            .ifPresent(stage::setBackupApprover);
                }
                stage.setSlaHours(Integer.parseInt(stageBody.getOrDefault("slaHours", 24).toString()));
                ruleStages.save(stage);
            }
        }
        auditLogs.save(new AuditLog("WORKFLOW_UPDATED", "ADMIN",
                null, resourceType + " / " + department + " routing updated"));
        return ResponseEntity.ok(Map.of("id", rule.getId()));
    }
}
