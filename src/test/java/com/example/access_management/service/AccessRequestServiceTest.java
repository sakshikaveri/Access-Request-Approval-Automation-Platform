package com.example.access_management.service;

import com.example.access_management.entity.AccessRequest;
import com.example.access_management.entity.User;
import com.example.access_management.repository.AccessRequestRepository;
import com.example.access_management.repository.AuditLogRepository;
import com.example.access_management.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccessRequestServiceTest {

    @Mock private AccessRequestRepository requestRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AccessRequestService service;

    private User requester;
    private User approver;

    @BeforeEach
    void setUp() {
        requester = new User();
        requester.setEmail("employee@example.com");
        requester.setRole("ROLE_USER");

        approver = new User();
        approver.setEmail("admin@example.com");
        approver.setRole("ROLE_ADMIN");
    }

    @Test
    void submit_createsPendingRequest() {
        when(userRepository.findByEmailIgnoreCase("employee@example.com")).thenReturn(Optional.of(requester));
        when(requestRepository.save(any(AccessRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        AccessRequest result = service.submit(
                "employee@example.com", AccessRequest.ResourceType.VPN, "Prod VPN", "Need remote access");

        assertEquals(AccessRequest.RequestStatus.PENDING, result.getStatus());
        assertEquals(requester, result.getRequester());
        verify(auditLogRepository).save(any());
    }

    @Test
    void approve_movesRequestFromPendingToApproved() {
        AccessRequest pending = new AccessRequest();
        pending.setId(1L);
        pending.setRequester(requester);
        pending.setStatus(AccessRequest.RequestStatus.PENDING);

        when(requestRepository.findById(1L)).thenReturn(Optional.of(pending));
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(approver));
        when(requestRepository.save(any(AccessRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        AccessRequest result = service.approve(1L, "admin@example.com", "Looks good");

        assertEquals(AccessRequest.RequestStatus.APPROVED, result.getStatus());
        assertEquals(approver, result.getDecidedBy());
        assertNotNull(result.getDecidedAt());
        verify(auditLogRepository).save(any());
    }

    @Test
    void approve_throwsWhenRequestAlreadyDecided() {
        AccessRequest alreadyApproved = new AccessRequest();
        alreadyApproved.setId(2L);
        alreadyApproved.setStatus(AccessRequest.RequestStatus.APPROVED);

        when(requestRepository.findById(2L)).thenReturn(Optional.of(alreadyApproved));

        assertThrows(IllegalStateException.class,
                () -> service.approve(2L, "admin@example.com", "note"));

        verify(requestRepository, never()).save(any());
    }

    @Test
    void findPending_returnsOnlyPendingRequests() {
        when(requestRepository.findByStatus(AccessRequest.RequestStatus.PENDING))
                .thenReturn(List.of(new AccessRequest()));

        List<AccessRequest> result = service.findPending();

        assertEquals(1, result.size());
        verify(requestRepository).findByStatus(AccessRequest.RequestStatus.PENDING);
    }
}
