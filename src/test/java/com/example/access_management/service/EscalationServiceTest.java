package com.example.access_management.service;

import com.example.access_management.entity.*;
import com.example.access_management.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EscalationServiceTest {

    @Mock private ApprovalStageRepository stageRepository;
    @Mock private ActivityEventRepository activityRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private AuditLogRepository auditRepository;

    @InjectMocks
    private EscalationService escalationService;

    private AccessRequest request;
    private ApprovalStage stage;
    private User backupApprover;

    @BeforeEach
    void setUp() {
        request = new AccessRequest();
        request.setId(1L);

        backupApprover = new User();
        backupApprover.setEmail("backup@example.com");

        stage = new ApprovalStage();
        stage.setId(10L);
        stage.setRequest(request);
        stage.setStageOrder(1);
        stage.setName("IT Approval");
        stage.setStatus(ApprovalStage.StageStatus.PENDING);
        stage.setDeadline(LocalDateTime.now().minusMinutes(10));
        stage.setBackupApprover(backupApprover);
    }

    @Test
    void escalateOverdueStages_escalatesActiveOverdueStage() {
        when(stageRepository.findAll()).thenReturn(List.of(stage));
        when(stageRepository.findByRequestOrderByStageOrderAsc(request))
                .thenReturn(List.of(stage));

        escalationService.escalateOverdueStages();

        assertTrue(stage.isEscalated());
        assertNotNull(stage.getEscalatedAt());

        verify(stageRepository).save(stage);
        verify(activityRepository).save(any(ActivityEvent.class));
        verify(auditRepository).save(any(AuditLog.class));
        verify(notificationRepository).save(argThat(notification ->
                notification.getRecipient() == backupApprover
                        && notification.getRequestId().equals(1L)));
    }

    @Test
    void escalateOverdueStages_doesNotEscalateFutureDeadline() {
        stage.setDeadline(LocalDateTime.now().plusMinutes(10));

        when(stageRepository.findAll()).thenReturn(List.of(stage));

        escalationService.escalateOverdueStages();

        assertFalse(stage.isEscalated());
        verifyNoInteractions(activityRepository, auditRepository, notificationRepository);
        verify(stageRepository, never()).save(any());
    }

    @Test
    void escalateOverdueStages_doesNotEscalateAlreadyEscalatedStage() {
        stage.setEscalated(true);

        when(stageRepository.findAll()).thenReturn(List.of(stage));

        escalationService.escalateOverdueStages();

        verify(stageRepository, never()).save(any());
        verifyNoInteractions(activityRepository, auditRepository, notificationRepository);
    }

    @Test
    void escalateOverdueStages_doesNotEscalateWithoutBackupApprover() {
        stage.setBackupApprover(null);

        when(stageRepository.findAll()).thenReturn(List.of(stage));

        escalationService.escalateOverdueStages();

        assertFalse(stage.isEscalated());
        verify(stageRepository, never()).save(any());
        verifyNoInteractions(activityRepository, auditRepository, notificationRepository);
    }

    @Test
    void escalateOverdueStages_doesNotEscalateLaterStageWhileEarlierStageIsPending() {
        ApprovalStage earlierStage = new ApprovalStage();
        earlierStage.setRequest(request);
        earlierStage.setStageOrder(1);
        earlierStage.setStatus(ApprovalStage.StageStatus.PENDING);

        stage.setStageOrder(2);

        when(stageRepository.findAll()).thenReturn(List.of(stage));
        when(stageRepository.findByRequestOrderByStageOrderAsc(request))
                .thenReturn(List.of(earlierStage, stage));

        escalationService.escalateOverdueStages();

        assertFalse(stage.isEscalated());
        verify(stageRepository, never()).save(any());
        verifyNoInteractions(activityRepository, auditRepository, notificationRepository);
    }
}
