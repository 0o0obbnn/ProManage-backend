package com.promanage.integration;

import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Project;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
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
    void whenTenantIdNotSet_thenBehaviorDependsOnConfig() {
        // This test checks what happens when no tenant is in context
        // With default-tenant-id: 0 or similar in config
        TenantContext.clear();
        
        // In strict mode, it might return nothing or throw error
        // For now, let's just see if it doesn't crash
        assertDoesNotThrow(() -> projectService.list());
    }
}
