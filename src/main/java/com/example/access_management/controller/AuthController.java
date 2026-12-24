package com.example.access_management.controller;

import com.example.access_management.dto.LoginRequest;
import com.example.access_management.dto.SignUpRequest;
import com.example.access_management.entity.AuditLog;
import com.example.access_management.entity.User;
import com.example.access_management.repository.AuditLogRepository;
import com.example.access_management.repository.UserRepository;
import com.example.access_management.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final JwtService jwtService;

    public AuthController(PasswordEncoder passwordEncoder,
                           UserRepository userRepository,
                           AuditLogRepository auditLogRepository,
                           JwtService jwtService) {
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.jwtService = jwtService;
    }

    @PostMapping("/signup")
    public ResponseEntity<String> signup(@RequestBody SignUpRequest request) {

        if (userRepository.findByEmailIgnoreCase(request.getEmail()).isPresent()) {
            return ResponseEntity.badRequest().body("Email already exists");
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole("ROLE_USER");
        user.setActive(true);
        user.setDepartment("GENERAL");

        userRepository.save(user);
        auditLogRepository.save(new AuditLog("USER_SIGNUP", user.getEmail(), null, "New user registered"));

        return ResponseEntity.ok("User registered successfully");
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {

    User user = userRepository.findByEmailIgnoreCase(request.getEmail())
            .orElse(null);
    
    if (user == null
            || !passwordEncoder.matches(request.getPassword(), user.getPassword())
            || !user.isActive()) {
            
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body("Invalid email or password");
    }

        String token = jwtService.generateToken(user.getEmail(), user.getRole());
        auditLogRepository.save(new AuditLog("USER_LOGIN", user.getEmail(), null, "Successful login"));

        return ResponseEntity.ok(Map.of(
                "token", token,
                "email", user.getEmail(),
                "role", user.getRole()
        ));
    }
}
