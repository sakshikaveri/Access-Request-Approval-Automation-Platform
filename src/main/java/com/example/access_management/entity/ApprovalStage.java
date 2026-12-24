package com.example.access_management.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "approval_stages")
public class ApprovalStage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "request_id")
    private AccessRequest request;
    @Column(nullable = false)
    private Integer stageOrder;
    @Column(nullable = false)
    private String name;
    @ManyToOne(optional = false)
    @JoinColumn(name = "assigned_approver_id")
    private User assignedApprover;
    @ManyToOne
    @JoinColumn(name = "backup_approver_id")
    private User backupApprover;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StageStatus status = StageStatus.PENDING;
    private LocalDateTime deadline;
    private LocalDateTime decidedAt;
    private LocalDateTime escalatedAt;
    @ManyToOne
    @JoinColumn(name = "decided_by_id")
    private User decidedBy;
    @Column(length = 1000)
    private String decisionNote;
    @Column(nullable = false)
    private boolean escalated;

    public enum StageStatus { PENDING, APPROVED, REJECTED }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public AccessRequest getRequest() { return request; }
    public void setRequest(AccessRequest request) { this.request = request; }
    public Integer getStageOrder() { return stageOrder; }
    public void setStageOrder(Integer stageOrder) { this.stageOrder = stageOrder; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public User getAssignedApprover() { return assignedApprover; }
    public void setAssignedApprover(User assignedApprover) { this.assignedApprover = assignedApprover; }
    public User getBackupApprover() { return backupApprover; }
    public void setBackupApprover(User backupApprover) { this.backupApprover = backupApprover; }
    public StageStatus getStatus() { return status; }
    public void setStatus(StageStatus status) { this.status = status; }
    public LocalDateTime getDeadline() { return deadline; }
    public void setDeadline(LocalDateTime deadline) { this.deadline = deadline; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public LocalDateTime getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(LocalDateTime escalatedAt) { this.escalatedAt = escalatedAt; }
    public User getDecidedBy() { return decidedBy; }
    public void setDecidedBy(User decidedBy) { this.decidedBy = decidedBy; }
    public String getDecisionNote() { return decisionNote; }
    public void setDecisionNote(String decisionNote) { this.decisionNote = decisionNote; }
    public boolean isEscalated() { return escalated; }
    public void setEscalated(boolean escalated) { this.escalated = escalated; }
}
