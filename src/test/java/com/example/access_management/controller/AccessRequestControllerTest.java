package com.example.access_management.controller;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.security.JwtAuthFilter;
import com.example.access_management.service.AccessRequestService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AccessRequestController.class)
class AccessRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AccessRequestService service;

    // Required because SecurityConfig wires JwtAuthFilter as a bean; not exercised in these slice tests.
    @MockBean
    private JwtAuthFilter jwtAuthFilter;

    @Test
    @WithMockUser(username = "employee@example.com", roles = "USER")
    void submit_asUser_returns201() throws Exception {
        AccessRequest created = new AccessRequest();
        created.setId(1L);
        when(service.submit(anyString(), any(), anyString(), anyString())).thenReturn(created);

        String body = """
                {"resourceType":"VPN","resourceName":"Prod VPN","justification":"remote work"}
                """;

        mockMvc.perform(post("/api/requests")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void pending_asAdmin_returns200() throws Exception {
        when(service.findPending()).thenReturn(List.of(new AccessRequest()));

        mockMvc.perform(get("/api/requests/pending"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "employee@example.com", roles = "USER")
    void pending_asRegularUser_isForbidden() throws Exception {
        // SecurityConfig restricts GET /api/requests/pending to ROLE_ADMIN
        mockMvc.perform(get("/api/requests/pending"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void approve_asAdmin_returns200() throws Exception {
        AccessRequest approved = new AccessRequest();
        approved.setId(5L);
        approved.setStatus(AccessRequest.RequestStatus.APPROVED);
        when(service.approve(eqLong(5L), anyString(), any())).thenReturn(approved);

        mockMvc.perform(post("/api/requests/5/approve")
                        .contentType("application/json")
                        .content("{\"note\":\"ok\"}"))
                .andExpect(status().isOk());
    }

    private static Long eqLong(long value) {
        return org.mockito.ArgumentMatchers.eq(value);
    }
}