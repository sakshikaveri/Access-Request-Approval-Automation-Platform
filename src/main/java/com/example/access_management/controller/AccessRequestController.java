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
    public ResponseEntity<List<AccessRequest>> mine(Authentication auth) {
        return ResponseEntity.ok(service.findMine(auth.getName()));
    }

    @GetMapping("/pending")
    public ResponseEntity<List<AccessRequest>> pending() {
        return ResponseEntity.ok(service.findPending());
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
}
