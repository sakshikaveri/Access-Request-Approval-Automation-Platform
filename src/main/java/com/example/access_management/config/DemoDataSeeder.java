package com.example.access_management.config;

import com.example.access_management.entity.*;
import com.example.access_management.repository.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;

@Configuration
@Profile({"dev", "render"})
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final WorkflowRuleRepository rules;
    private final WorkflowStageRepository ruleStages;
    private final AccessRequestRepository requests;
    private final ApprovalStageRepository approvalStages;
    private final ActivityEventRepository events;
    private final NotificationRepository notifications;
    private final AuditLogRepository auditLogs;

    public DemoDataSeeder(UserRepository users, PasswordEncoder passwords,
                          WorkflowRuleRepository rules, WorkflowStageRepository ruleStages,
                          AccessRequestRepository requests, ApprovalStageRepository approvalStages,
                          ActivityEventRepository events, NotificationRepository notifications,
                          AuditLogRepository auditLogs) {
        this.users = users; this.passwords = passwords; this.rules = rules;
        this.ruleStages = ruleStages; this.requests = requests; this.approvalStages = approvalStages;
        this.events = events; this.notifications = notifications; this.auditLogs = auditLogs;
    }

    @Override
    public void run(String... args) {
        User admin = user("Alex Morgan", "admin@accessflow.local", "ROLE_ADMIN", "Platform");
        User requester = user("Jamie Rivera", "requester@accessflow.local", "ROLE_USER", "Engineering");
        User itApprover = user("Priya Shah", "it.approver@accessflow.local", "ROLE_APPROVER", "IT");
        User teamLead = user("Marcus Lee", "lead.approver@accessflow.local", "ROLE_APPROVER", "Engineering");
        User dbOwner = user("Sofia Chen", "db.owner@accessflow.local", "ROLE_APPROVER", "Data");
        User appOwner = user("Noah Williams", "app.owner@accessflow.local", "ROLE_APPROVER", "Engineering");
        User backup = user("Taylor Kim", "backup.approver@accessflow.local", "ROLE_APPROVER", "Platform");

        createRule(AccessRequest.ResourceType.VPN, "GENERAL", itApprover, backup,
                "IT Operations", 8);
        createRule(AccessRequest.ResourceType.DATABASE, "GENERAL", teamLead, backup,
                "Team Lead", 24);
        createRule(AccessRequest.ResourceType.TOOL, "GENERAL", appOwner, backup,
                "Application Owner", 24);

        WorkflowRule dbRule = rules.findByResourceTypeAndDepartment(AccessRequest.ResourceType.DATABASE, "GENERAL").orElseThrow();
        if (ruleStages.findByRuleOrderByStageOrderAsc(dbRule).size() == 1) {
            WorkflowStage second = new WorkflowStage();
            second.setRule(dbRule); second.setStageOrder(2); second.setName("Database Owner");
            second.setApprover(dbOwner); second.setBackupApprover(backup); second.setSlaHours(24);
            ruleStages.save(second);
        }

        if (requests.count() > 0) return;

        LocalDateTime now = LocalDateTime.now();
        for (int i = 1; i <= 20; i++) {
            AccessRequest.ResourceType type = i % 3 == 0 ? AccessRequest.ResourceType.TOOL
                    : i % 3 == 1 ? AccessRequest.ResourceType.DATABASE : AccessRequest.ResourceType.VPN;
            AccessRequest r = new AccessRequest();
            r.setRequester(requester);
            r.setResourceType(type);
            r.setResourceName(type == AccessRequest.ResourceType.DATABASE ? "Production Reporting DB"
                    : type == AccessRequest.ResourceType.VPN ? "Corporate VPN" : "Jira Deployment Tool");
            r.setJustification("Fictional quarterly project access request #" + i);
            r.setRequestedAt(now.minusHours(30 - i));
            r.setStatus(i == 2 ? AccessRequest.RequestStatus.REJECTED
                    : i <= 12 ? AccessRequest.RequestStatus.APPROVED
                    : i == 20 ? AccessRequest.RequestStatus.PENDING
                    : i % 4 == 0 ? AccessRequest.RequestStatus.PENDING : AccessRequest.RequestStatus.APPROVED);
            if (r.getStatus() != AccessRequest.RequestStatus.PENDING) {
                r.setDecidedAt(r.getRequestedAt().plusHours(i % 5 + 2));
                r.setDecidedBy(i == 2 ? teamLead : admin);
                r.setDecisionNote(i == 2 ? "Business justification needs review" : "Approved for demonstration");
            }
            r = requests.save(r);
            events.save(new ActivityEvent(r, "SUBMITTED", requester.getEmail(), null, null,
                    "Request submitted by demo requester"));

            if (type == AccessRequest.ResourceType.DATABASE) {
                createStage(r, 1, "Team Lead", teamLead, backup, 24,
                        i == 20 ? LocalDateTime.now().minusHours(2) : r.getRequestedAt().plusHours(24),
                        i == 20);
                createStage(r, 2, "Database Owner", dbOwner, backup, 24,
                        r.getRequestedAt().plusHours(48), false);
            } else if (type == AccessRequest.ResourceType.VPN) {
                createStage(r, 1, "IT Operations", itApprover, backup, 8,
                        r.getRequestedAt().plusHours(8), i == 17);
            } else {
                createStage(r, 1, "Application Owner", appOwner, backup, 24,
                        r.getRequestedAt().plusHours(24), false);
            }
            auditLogs.save(new AuditLog("REQUEST_CREATED", requester.getEmail(), r.getId(),
                    "Demo request " + r.getResourceType()));

            if (i == 20) {
                Notification notification = new Notification();
                notification.setRecipient(backup);
                notification.setTitle("Escalated approval request");
                notification.setMessage("Request #"+r.getId()+" exceeded its SLA");
                notification.setRequestId(r.getId());
                notification.setReadFlag(false);
                notifications.save(notification);
            }
        }
    }

    private User user(String name, String email, String role, String department) {
        return users.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setName(name); u.setEmail(email); u.setPassword(passwords.encode("Demo123!"));
            u.setRole(role); u.setDepartment(department); u.setActive(true);
            return users.save(u);
        });
    }

    private void createRule(AccessRequest.ResourceType type, String department,
                            User approver, User backup, String name, int sla) {
        WorkflowRule rule = rules.findByResourceTypeAndDepartment(type, department).orElseGet(() -> {
            WorkflowRule r = new WorkflowRule();
            r.setResourceType(type); r.setDepartment(department); r.setActive(true);
            return rules.save(r);
        });
        if (ruleStages.findByRuleOrderByStageOrderAsc(rule).isEmpty()) {
            WorkflowStage stage = new WorkflowStage();
            stage.setRule(rule); stage.setStageOrder(1); stage.setName(name);
            stage.setApprover(approver); stage.setBackupApprover(backup); stage.setSlaHours(sla);
            ruleStages.save(stage);
        }
    }

    private void createStage(AccessRequest r, int order, String name, User approver, User backup,
                             int sla, LocalDateTime deadline, boolean overdueEscalated) {
        ApprovalStage stage = new ApprovalStage();
        stage.setRequest(r); stage.setStageOrder(order); stage.setName(name);
        stage.setAssignedApprover(approver); stage.setBackupApprover(backup);
        stage.setDeadline(deadline);
        if (r.getStatus() == AccessRequest.RequestStatus.PENDING
                && order == 1) {
            stage.setStatus(ApprovalStage.StageStatus.PENDING);
        } else if (r.getStatus() == AccessRequest.RequestStatus.APPROVED) {
            stage.setStatus(ApprovalStage.StageStatus.APPROVED);
            stage.setDecidedAt(r.getDecidedAt());
        } else if (r.getStatus() == AccessRequest.RequestStatus.REJECTED) {
            stage.setStatus(ApprovalStage.StageStatus.REJECTED);
        }
        stage.setEscalated(overdueEscalated);
        if (overdueEscalated) stage.setEscalatedAt(LocalDateTime.now());
        approvalStages.save(stage);
    }
}
