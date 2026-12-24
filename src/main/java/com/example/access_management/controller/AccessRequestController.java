package com.example.access_management.controller;

import com.example.access_management.dto.AccessRequestCreateDto;
import com.example.access_management.dto.DecisionDto;
import com.example.access_management.entity.AccessRequest;
import com.example.access_management.service.AccessRequestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/requests")
public class AccessRequestController {

    private final AccessRequestService service;

    public AccessRequestController(AccessRequestService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AccessRequest> submit(@RequestBody AccessRequestCreateDto dto,
                                                 Authentication auth) {
        String email = auth.getName();
        AccessRequest created = service.submit(email, dto.getResourceType(), dto.getResourceName(), dto.getJustification());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/mine")
    public ResponseEntity<List<Map<String, Object>>> mine(Authentication auth) {
        List<Map<String, Object>> rows = service.findMine(auth.getName()).stream()
                .map(this::summary).collect(Collectors.toList());
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/pending")
    public ResponseEntity<List<Map<String, Object>>> pending() {
        return ResponseEntity.ok(service.findPending().stream().map(this::summary).collect(Collectors.toList()));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<AccessRequest> approve(@PathVariable Long id,
                                                  @RequestBody(required = false) DecisionDto dto,
                                                  Authentication auth) {
        String note = dto != null ? dto.getNote() : null;
        return ResponseEntity.ok(service.approve(id, auth.getName(), note));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<AccessRequest> reject(@PathVariable Long id,
                                                 @RequestBody(required = false) DecisionDto dto,
                                                 Authentication auth) {
        String note = dto != null ? dto.getNote() : null;
        return ResponseEntity.ok(service.reject(id, auth.getName(), note));
    }

    private Map<String, Object> summary(AccessRequest request) {
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("id", request.getId());
        row.put("resourceType", request.getResourceType());
        row.put("resourceName", request.getResourceName());
        row.put("justification", request.getJustification());
        row.put("status", request.getStatus());
        row.put("requestedAt", request.getRequestedAt());
        row.put("decidedAt", request.getDecidedAt());
        return row;
    }
}
