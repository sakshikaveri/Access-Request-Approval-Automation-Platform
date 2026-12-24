package com.example.access_management.service;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.entity.ApprovalStage;
import com.example.access_management.entity.ActivityEvent;
import com.example.access_management.entity.AuditLog;
import com.example.access_management.entity.Notification;
import com.example.access_management.repository.ActivityEventRepository;
import com.example.access_management.repository.ApprovalStageRepository;
import com.example.access_management.repository.AuditLogRepository;
import com.example.access_management.repository.NotificationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EscalationService {
    private final ApprovalStageRepository stageRepository;
    private final ActivityEventRepository activityRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditRepository;

    public EscalationService(ApprovalStageRepository stageRepository,
                             ActivityEventRepository activityRepository,
                             NotificationRepository notificationRepository,
                             AuditLogRepository auditRepository) {
        this.stageRepository = stageRepository;
        this.activityRepository = activityRepository;
        this.notificationRepository = notificationRepository;
        this.auditRepository = auditRepository;
    }

    @Scheduled(fixedDelayString = "${app.escalation.delay-ms:300000}")
    @Transactional
    public void escalateOverdueStages() {
        LocalDateTime now = LocalDateTime.now();
        for (ApprovalStage stage : stageRepository.findAll()) {
            if (stage.getStatus() != ApprovalStage.StageStatus.PENDING
                    || stage.getDeadline() == null
                    || !stage.getDeadline().isBefore(now)
                    || stage.isEscalated()) continue;

            if (stage.getBackupApprover() == null) continue;

            List<ApprovalStage> prior = stageRepository.findByRequestOrderByStageOrderAsc(stage.getRequest());
            boolean active = prior.stream()
                    .filter(s -> s.getStatus() == ApprovalStage.StageStatus.PENDING)
                    .map(ApprovalStage::getStageOrder)
                    .min(Integer::compareTo)
                    .map(first -> first.equals(stage.getStageOrder()))
                    .orElse(false);
            if (!active) continue;

            stage.setEscalated(true);
            stage.setEscalatedAt(now);
            stageRepository.save(stage);

            activityRepository.save(new ActivityEvent(stage.getRequest(), "ESCALATED",
                    "SYSTEM", stage.getStageOrder(), stage.getName(),
                    "Escalated to " + stage.getBackupApprover().getEmail()));
            auditRepository.save(new AuditLog("SLA_ESCALATED", "SYSTEM",
                    stage.getRequest().getId(), "Stage " + stage.getName() + " escalated"));

            Notification notification = new Notification();
            notification.setRecipient(stage.getBackupApprover());
            notification.setTitle("Escalated approval request");
            notification.setMessage("Request #" + stage.getRequest().getId() + " requires action");
            notification.setRequestId(stage.getRequest().getId());
            notificationRepository.save(notification);
        }
    }
}
