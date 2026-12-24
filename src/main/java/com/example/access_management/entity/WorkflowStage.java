package com.example.access_management.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "workflow_stages")
public class WorkflowStage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "rule_id")
    private WorkflowRule rule;
    @Column(nullable = false)
    private Integer stageOrder;
    @Column(nullable = false)
    private String name;
    @ManyToOne(optional = false)
    @JoinColumn(name = "approver_id")
    private User approver;
    @ManyToOne
    @JoinColumn(name = "backup_approver_id")
    private User backupApprover;
    @Column(nullable = false)
    private Integer slaHours;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public WorkflowRule getRule() { return rule; }
    public void setRule(WorkflowRule rule) { this.rule = rule; }
    public Integer getStageOrder() { return stageOrder; }
    public void setStageOrder(Integer stageOrder) { this.stageOrder = stageOrder; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public User getApprover() { return approver; }
    public void setApprover(User approver) { this.approver = approver; }
    public User getBackupApprover() { return backupApprover; }
    public void setBackupApprover(User backupApprover) { this.backupApprover = backupApprover; }
    public Integer getSlaHours() { return slaHours; }
    public void setSlaHours(Integer slaHours) { this.slaHours = slaHours; }
}
