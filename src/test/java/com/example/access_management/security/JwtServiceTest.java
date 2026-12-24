package com.example.access_management.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    private static final String TEST_SECRET =
            "accessflow-test-secret-key-at-least-32-bytes-long";

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();

        ReflectionTestUtils.setField(jwtService, "secret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "expirationMs", 3600000L);
    }

    @Test
    void generateToken_containsCorrectEmailAndRole() {
        String token = jwtService.generateToken(
                "employee@example.com", "ROLE_USER");

        Claims claims = jwtService.parseClaims(token);

        assertEquals("employee@example.com", claims.getSubject());
        assertEquals("ROLE_USER", claims.get("role", String.class));
    }

    @Test
    void isValid_returnsTrueForValidToken() {
        String token = jwtService.generateToken(
                "employee@example.com", "ROLE_USER");

        assertTrue(jwtService.isValid(token));
    }

    @Test
    void isValid_returnsFalseForInvalidToken() {
        assertFalse(jwtService.isValid("this-is-not-a-valid-jwt"));
    }

    @Test
    void isValid_returnsFalseForExpiredToken() {
        ReflectionTestUtils.setField(jwtService, "expirationMs", -1000L);

        String token = jwtService.generateToken(
                "employee@example.com", "ROLE_USER");

        assertFalse(jwtService.isValid(token));
    }
}
