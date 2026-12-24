CREATE TABLE users (
    id INT NOT NULL AUTO_INCREMENT,
    active BIT(1) NOT NULL,
    department VARCHAR(100) DEFAULT NULL,
    email VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE access_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    decided_at DATETIME(6) DEFAULT NULL,
    decision_note VARCHAR(1000) DEFAULT NULL,
    justification VARCHAR(1000) NOT NULL,
    requested_at DATETIME(6) NOT NULL,
    resource_name VARCHAR(255) NOT NULL,
    resource_type ENUM('DATABASE','TOOL','VPN') NOT NULL,
    status ENUM('APPROVED','PENDING','REJECTED') NOT NULL,
    decided_by_id INT DEFAULT NULL,
    requester_id INT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_access_requests_decided_by (decided_by_id),
    KEY idx_access_requests_requester (requester_id),
    CONSTRAINT fk_access_requests_decided_by
        FOREIGN KEY (decided_by_id) REFERENCES users(id),
    CONSTRAINT fk_access_requests_requester
        FOREIGN KEY (requester_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE activity_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_email VARCHAR(255) NOT NULL,
    remarks VARCHAR(1000) DEFAULT NULL,
    stage_name VARCHAR(255) DEFAULT NULL,
    stage_order INT DEFAULT NULL,
    timestamp DATETIME(6) NOT NULL,
    type VARCHAR(255) NOT NULL,
    request_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_activity_events_request (request_id),
    CONSTRAINT fk_activity_events_request
        FOREIGN KEY (request_id) REFERENCES access_requests(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE approval_stages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    deadline DATETIME(6) DEFAULT NULL,
    decided_at DATETIME(6) DEFAULT NULL,
    decision_note VARCHAR(1000) DEFAULT NULL,
    escalated BIT(1) NOT NULL,
    escalated_at DATETIME(6) DEFAULT NULL,
    name VARCHAR(255) NOT NULL,
    stage_order INT NOT NULL,
    status ENUM('APPROVED','PENDING','REJECTED') NOT NULL,
    assigned_approver_id INT NOT NULL,
    backup_approver_id INT DEFAULT NULL,
    decided_by_id INT DEFAULT NULL,
    request_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_approval_stages_assigned_approver (assigned_approver_id),
    KEY idx_approval_stages_backup_approver (backup_approver_id),
    KEY idx_approval_stages_decided_by (decided_by_id),
    KEY idx_approval_stages_request (request_id),
    CONSTRAINT fk_approval_stages_assigned_approver
        FOREIGN KEY (assigned_approver_id) REFERENCES users(id),
    CONSTRAINT fk_approval_stages_backup_approver
        FOREIGN KEY (backup_approver_id) REFERENCES users(id),
    CONSTRAINT fk_approval_stages_decided_by
        FOREIGN KEY (decided_by_id) REFERENCES users(id),
    CONSTRAINT fk_approval_stages_request
        FOREIGN KEY (request_id) REFERENCES access_requests(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    action VARCHAR(255) NOT NULL,
    details VARCHAR(1000) DEFAULT NULL,
    performed_by_email VARCHAR(255) NOT NULL,
    target_request_id BIGINT DEFAULT NULL,
    timestamp DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) NOT NULL,
    message VARCHAR(1000) DEFAULT NULL,
    read_flag BIT(1) NOT NULL,
    request_id BIGINT DEFAULT NULL,
    title VARCHAR(255) NOT NULL,
    recipient_id INT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notifications_recipient (recipient_id),
    CONSTRAINT fk_notifications_recipient
        FOREIGN KEY (recipient_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE workflow_rules (
    id BIGINT NOT NULL AUTO_INCREMENT,
    active BIT(1) NOT NULL,
    department VARCHAR(255) NOT NULL,
    resource_type ENUM('DATABASE','TOOL','VPN') NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_workflow_rules_resource_department (resource_type, department)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE workflow_stages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    sla_hours INT NOT NULL,
    stage_order INT NOT NULL,
    approver_id INT NOT NULL,
    backup_approver_id INT DEFAULT NULL,
    rule_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_workflow_stages_approver (approver_id),
    KEY idx_workflow_stages_backup_approver (backup_approver_id),
    KEY idx_workflow_stages_rule (rule_id),
    CONSTRAINT fk_workflow_stages_approver
        FOREIGN KEY (approver_id) REFERENCES users(id),
    CONSTRAINT fk_workflow_stages_backup_approver
        FOREIGN KEY (backup_approver_id) REFERENCES users(id),
    CONSTRAINT fk_workflow_stages_rule
        FOREIGN KEY (rule_id) REFERENCES workflow_rules(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
