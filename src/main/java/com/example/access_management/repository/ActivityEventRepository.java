package com.example.access_management.repository;

import com.example.access_management.entity.ActivityEvent;
import com.example.access_management.entity.AccessRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ActivityEventRepository extends JpaRepository<ActivityEvent, Long> {
    List<ActivityEvent> findByRequestOrderByTimestampAsc(AccessRequest request);
}
