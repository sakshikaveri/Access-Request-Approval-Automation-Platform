package com.example.access_management.repository;

import com.example.access_management.entity.ApprovalStage;
import com.example.access_management.entity.AccessRequest;
import com.example.access_management.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApprovalStageRepository extends JpaRepository<ApprovalStage, Long> {
    List<ApprovalStage> findByRequestOrderByStageOrderAsc(AccessRequest request);
    List<ApprovalStage> findByRequestAndStatus(AccessRequest request, ApprovalStage.StageStatus status);
    List<ApprovalStage> findByStatusAndAssignedApprover(ApprovalStage.StageStatus status, User assignedApprover);
}
