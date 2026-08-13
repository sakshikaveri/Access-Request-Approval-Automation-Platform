package com.example.access_management.controller;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.security.JwtAuthFilter;
import com.example.access_management.service.AccessRequestService;

import jakarta.servlet.FilterChain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.access_management.security.SecurityConfig;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

@WebMvcTest(controllers = AccessRequestController.class)
@Import(SecurityConfig.class)
class AccessRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;


    @MockitoBean
    private AccessRequestService service;

    // Required because SecurityConfig wires JwtAuthFilter as a bean; not exercised
    // in these slice tests.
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
                .andDo(print())
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void pending_asAdmin_returns200() throws Exception {
        when(service.findPending()).thenReturn(List.of(new AccessRequest()));

        mockMvc.perform(get("/api/requests/pending"))
                .andDo(print())
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "employee@example.com", roles = "USER")
    void pending_asRegularUser_isForbidden() throws Exception {
        mockMvc.perform(get("/api/requests/pending"))
                .andDo(print())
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
