package com.example.access_management.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "activity_events")
public class ActivityEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "request_id")
    private AccessRequest request;
    @Column(nullable = false)
    private String type;
    @Column(nullable = false)
    private String actorEmail;
    private Integer stageOrder;
    private String stageName;
    @Column(length = 1000)
    private String remarks;
    @Column(nullable = false)
    private LocalDateTime timestamp = LocalDateTime.now();

    public ActivityEvent() {}
    public ActivityEvent(AccessRequest request, String type, String actorEmail, Integer stageOrder, String stageName, String remarks) {
        this.request = request; this.type = type; this.actorEmail = actorEmail;
        this.stageOrder = stageOrder; this.stageName = stageName; this.remarks = remarks;
    }
    public Long getId() { return id; }
    public AccessRequest getRequest() { return request; }
    public String getType() { return type; }
    public String getActorEmail() { return actorEmail; }
    public Integer getStageOrder() { return stageOrder; }
    public String getStageName() { return stageName; }
    public String getRemarks() { return remarks; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
