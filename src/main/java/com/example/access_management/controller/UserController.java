package com.example.access_management.controller;

import com.example.access_management.entity.User;
import com.example.access_management.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
public class UserController {
    private final UserRepository userRepository;
    public UserController(UserRepository userRepository) { this.userRepository = userRepository; }

    @GetMapping("/profile")
    public ResponseEntity<?> userProfile(Authentication auth) {
        User user = userRepository.findByEmailIgnoreCase(auth.getName()).orElseThrow();
        return ResponseEntity.ok(Map.of("id", user.getId(), "name", user.getName(), "email", user.getEmail(),
                "role", user.getRole(), "department", user.getDepartment(), "active", user.isActive()));
    }
}
