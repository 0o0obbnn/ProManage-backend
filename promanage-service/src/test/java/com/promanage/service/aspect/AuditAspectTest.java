package com.promanage.service.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.audit.Auditable;
import com.promanage.common.entity.User;
import com.promanage.service.entity.AuditLog;
import com.promanage.service.service.IAuditLogService;
import com.promanage.service.service.IUserService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditAspectTest {

    @Mock
    private IAuditLogService auditLogService;

    @Mock
    private IUserService userService;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @InjectMocks
    private AuditAspect auditAspect;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("写操作成功时写入SUCCESS审计")
    void auditWriteOperations_success() throws Throwable {
        setupAuthenticatedUser(7L);
        setupRequest("POST", "/api/v1/events/batch", "10.0.0.1");

        User user = new User();
        user.setId(7L);
        user.setOrganizationId(99L);
        when(userService.getById(7L)).thenReturn(user);
        when(objectMapper.writeValueAsBytes(any())).thenReturn("{}".getBytes());

        Method method = DemoController.class.getMethod("createEvent", String.class);
        when(methodSignature.getMethod()).thenReturn(method);
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(joinPoint.getArgs()).thenReturn(new Object[]{"payload"});
        when(joinPoint.proceed()).thenReturn("ok");

        Object result = auditAspect.auditWriteOperations(joinPoint);
        assertEquals("ok", result);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogService).save(captor.capture());
        AuditLog saved = captor.getValue();
        assertEquals(99L, saved.getOrganizationId());
        assertEquals(7L, saved.getActorId());
        assertEquals("USER", saved.getActorType());
        assertEquals("INGEST_EVENT", saved.getAction());
        assertEquals("UserEvent", saved.getResourceType());
        assertEquals("SUCCESS", saved.getResult());
    }

    @Test
    @DisplayName("写操作异常时写入FAILURE审计并抛出原异常")
    void auditWriteOperations_failure() throws Throwable {
        setupAuthenticatedUser(7L);
        setupRequest("DELETE", "/api/v1/projects/12/tasks/34", "192.168.1.9");

        User user = new User();
        user.setId(7L);
        user.setOrganizationId(88L);
        when(userService.getById(7L)).thenReturn(user);
        when(objectMapper.writeValueAsBytes(any())).thenReturn("{}".getBytes());

        Method method = DemoController.class.getMethod("deleteTask", String.class);
        when(methodSignature.getMethod()).thenReturn(method);
        when(methodSignature.getDeclaringType()).thenReturn(DemoController.class);
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(joinPoint.getArgs()).thenReturn(new Object[]{"34"});
        when(joinPoint.proceed()).thenThrow(new IllegalStateException("boom"));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> auditAspect.auditWriteOperations(joinPoint)
        );
        assertEquals("boom", ex.getMessage());

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogService).save(captor.capture());
        AuditLog saved = captor.getValue();
        assertEquals("DELETE", saved.getAction());
        assertEquals("34", saved.getResourceId());
        assertEquals("FAILURE", saved.getResult());
        assertEquals("IllegalStateException", saved.getErrorCode());
    }

    private void setupAuthenticatedUser(Long userId) {
        UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken("tester", "N/A", Collections.emptyList());
        token.setDetails(Map.of("userId", userId));
        SecurityContextHolder.getContext().setAuthentication(token);
    }

    private void setupRequest(String method, String uri, String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.addHeader("X-Forwarded-For", ip);
        request.addHeader("User-Agent", "JUnit");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    static class DemoController {
        @Auditable(action = "INGEST_EVENT", resourceType = "UserEvent")
        @PostMapping("/batch")
        public String createEvent(String payload) {
            return payload;
        }

        @DeleteMapping("/tasks/{id}")
        public String deleteTask(String id) {
            return id;
        }
    }
}
