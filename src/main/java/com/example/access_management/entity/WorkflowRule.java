package com.example.access_management.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "workflow_rules", uniqueConstraints = @UniqueConstraint(columnNames = {"resource_type", "department"}))
public class WorkflowRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false)
    private AccessRequest.ResourceType resourceType;
    @Column(nullable = false)
    private String department = "GENERAL";
    @Column(nullable = false)
    private boolean active = true;
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public AccessRequest.ResourceType getResourceType() { return resourceType; }
    public void setResourceType(AccessRequest.ResourceType resourceType) { this.resourceType = resourceType; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
