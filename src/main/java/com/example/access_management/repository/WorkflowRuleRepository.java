package com.example.access_management.repository;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.entity.WorkflowRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface WorkflowRuleRepository extends JpaRepository<WorkflowRule, Long> {
    Optional<WorkflowRule> findByResourceTypeAndDepartmentAndActiveTrue(AccessRequest.ResourceType resourceType, String department);
    Optional<WorkflowRule> findByResourceTypeAndDepartment(AccessRequest.ResourceType resourceType, String department);
}
