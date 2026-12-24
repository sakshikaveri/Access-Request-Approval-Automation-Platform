package com.example.access_management.repository;

import com.example.access_management.entity.WorkflowRule;
import com.example.access_management.entity.WorkflowStage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WorkflowStageRepository extends JpaRepository<WorkflowStage, Long> {
    List<WorkflowStage> findByRuleOrderByStageOrderAsc(WorkflowRule rule);
}
