package com.example.access_management.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String action; // e.g. "REQUEST_CREATED", "REQUEST_APPROVED", "REQUEST_REJECTED"

    @Column(nullable = false)
    private String performedByEmail;

    private Long targetRequestId;

    @Column(nullable = false)
    private LocalDateTime timestamp = LocalDateTime.now();

    @Column(length = 1000)
    private String details;

    public AuditLog() {}

    public AuditLog(String action, String performedByEmail, Long targetRequestId, String details) {
        this.action = action;
        this.performedByEmail = performedByEmail;
        this.targetRequestId = targetRequestId;
        this.details = details;
    }

    public Long getId() { return id; }
    public String getAction() { return action; }
    public String getPerformedByEmail() { return performedByEmail; }
    public Long getTargetRequestId() { return targetRequestId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getDetails() { return details; }
}
