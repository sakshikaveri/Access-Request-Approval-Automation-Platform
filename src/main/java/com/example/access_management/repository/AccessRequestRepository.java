package com.example.access_management.repository;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, Long> {
    List<AccessRequest> findByRequester(User requester);
    List<AccessRequest> findByStatus(AccessRequest.RequestStatus status);
}
