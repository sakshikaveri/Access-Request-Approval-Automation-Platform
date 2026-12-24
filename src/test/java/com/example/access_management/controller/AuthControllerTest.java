package com.example.access_management.controller;

import com.example.access_management.entity.User;
import com.example.access_management.repository.AuditLogRepository;
import com.example.access_management.repository.UserRepository;
import com.example.access_management.security.JwtAuthFilter;
import com.example.access_management.security.JwtService;
import com.example.access_management.security.SecurityConfig;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private AuditLogRepository auditLogRepository;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private JwtAuthFilter jwtAuthFilter;

    @BeforeEach
    void setUp() throws Exception {
        doAnswer(invocation -> {
            FilterChain chain = invocation.getArgument(2);
            chain.doFilter(
                    invocation.getArgument(0),
                    invocation.getArgument(1));
            return null;
        }).when(jwtAuthFilter).doFilter(any(), any(), any());
    }

    @Test
    void login_withValidCredentials_returnsToken() throws Exception {

        User user = new User();
        user.setEmail("user@example.com");
        user.setPassword("encoded-password");
        user.setRole("ROLE_USER");
        user.setActive(true);

        when(userRepository.findByEmailIgnoreCase("user@example.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("password123", "encoded-password"))
                .thenReturn(true);

        when(jwtService.generateToken("user@example.com", "ROLE_USER"))
                .thenReturn("generated-jwt-token");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "user@example.com",
                            "password": "password123"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("generated-jwt-token"))
                .andExpect(jsonPath("$.email").value("user@example.com"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));

        verify(auditLogRepository).save(any());
    }

    @Test
    void login_withUnknownEmail_returns401() throws Exception {

        when(userRepository.findByEmailIgnoreCase("unknown@example.com"))
                .thenReturn(Optional.empty());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "unknown@example.com",
                            "password": "password123"
                        }
                        """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(jwtService, auditLogRepository);
    }

    @Test
    void login_withIncorrectPassword_returns401() throws Exception {

        User user = new User();
        user.setEmail("user@example.com");
        user.setPassword("encoded-password");
        user.setActive(true);

        when(userRepository.findByEmailIgnoreCase("user@example.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("wrong-password", "encoded-password"))
                .thenReturn(false);

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "user@example.com",
                            "password": "wrong-password"
                        }
                        """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(jwtService, auditLogRepository);
    }

    @Test
    void login_withInactiveAccount_returns401() throws Exception {

        User user = new User();
        user.setEmail("user@example.com");
        user.setPassword("encoded-password");
        user.setActive(false);

        when(userRepository.findByEmailIgnoreCase("user@example.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("password123", "encoded-password"))
                .thenReturn(true);

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "user@example.com",
                            "password": "password123"
                        }
                        """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(jwtService, auditLogRepository);
    }
}