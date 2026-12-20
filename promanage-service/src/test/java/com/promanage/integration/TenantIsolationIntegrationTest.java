package com.promanage.integration;

import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Project;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.MyBatisSystemException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@ActiveProfiles("integration")
@EnabledIfSystemProperty(named = "run.integration.tests", matches = "true")
class TenantIsolationIntegrationTest {

    @Autowired
    private IProjectService projectService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void whenTenantIdSet_thenOnlyReturnTenantProjects() {
        // Create projects for different tenants
        // Note: In a real integration test with MyBatisPlus interceptor, 
        // we might need to use a real database or a mock that respects the interceptor.
        
        // Tenant 1
        TenantContext.setTenantId(1L);
        Project p1 = new Project();
        p1.setName("Tenant 1 Project");
        p1.setCode("T1-PROJ");
        p1.setOrganizationId(1L);
        p1.setOwnerId(1L);
        projectService.save(p1);

        // Tenant 2
        TenantContext.setTenantId(2L);
        Project p2 = new Project();
        p2.setName("Tenant 2 Project");
        p2.setCode("T2-PROJ");
        p2.setOrganizationId(2L);
        p2.setOwnerId(1L);
        projectService.save(p2);

        // Verify Tenant 1 only sees their project
        TenantContext.setTenantId(1L);
        List<Project> tenant1Projects = projectService.list();
        assertTrue(tenant1Projects.stream().allMatch(p -> p.getOrganizationId().equals(1L)));
        assertTrue(tenant1Projects.stream().anyMatch(p -> p.getName().equals("Tenant 1 Project")));
        assertFalse(tenant1Projects.stream().anyMatch(p -> p.getName().equals("Tenant 2 Project")));

        // Verify Tenant 2 only sees their project
        TenantContext.setTenantId(2L);
        List<Project> tenant2Projects = projectService.list();
        assertTrue(tenant2Projects.stream().allMatch(p -> p.getOrganizationId().equals(2L)));
        assertTrue(tenant2Projects.stream().anyMatch(p -> p.getName().equals("Tenant 2 Project")));
        assertFalse(tenant2Projects.stream().anyMatch(p -> p.getName().equals("Tenant 1 Project")));
    }

    @Test
    void whenNoAuthenticationAndTenantIdNotSet_thenKeepStartupFallback() {
        TenantContext.clear();

        assertDoesNotThrow(() -> projectService.list());
    }

    @Test
    void whenAuthenticatedAndTenantIdNotSet_thenTenantScopedQueryFailsClosed() {
        TenantContext.clear();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        "authenticated-user",
                        "N/A",
                        List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        MyBatisSystemException exception = assertThrows(
                MyBatisSystemException.class,
                () -> projectService.list());
        assertTrue(exception.getMessage().contains("Tenant context is required"));
        assertTrue(hasCause(exception, AccessDeniedException.class));
    }

    private static boolean hasCause(Throwable throwable, Class<? extends Throwable> causeType) {
        Throwable current = throwable;
        while (current != null) {
            if (causeType.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
