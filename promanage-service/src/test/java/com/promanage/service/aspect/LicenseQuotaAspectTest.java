package com.promanage.service.aspect;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.dto.CreateProjectRequestDTO;
import com.promanage.service.ILicenseService;
import com.promanage.service.IPermissionService;
import com.promanage.service.IUserService;
import com.promanage.service.dto.request.CreateDocumentRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.License;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import org.aspectj.lang.JoinPoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LicenseQuotaAspectTest {

    @Mock
    private ILicenseService licenseService;

    @Mock
    private IPermissionService permissionService;

    @Mock
    private IUserService userService;

    @Mock
    private ProjectMapper projectMapper;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private JoinPoint joinPoint;

    @InjectMocks
    private LicenseQuotaAspect licenseQuotaAspect;

    @Test
    @DisplayName("Project quota check - under limit")
    void checkProjectQuota_underLimit() {
        Long creatorId = 1L;
        Long orgId = 10L;
        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setOrganizationId(orgId);

        User user = new User();
        user.setId(creatorId);
        user.setOrganizationId(orgId);

        License license = new License();
        license.setPlanType("FREE");
        license.setStatus("ACTIVE");

        when(joinPoint.getArgs()).thenReturn(new Object[]{request, creatorId});
        when(permissionService.isSuperAdmin(creatorId)).thenReturn(false);
        when(userService.getById(creatorId)).thenReturn(user);
        when(licenseService.ensureTrialLicense(eq(orgId), any())).thenReturn(license);
        when(projectMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(3L);

        assertDoesNotThrow(() -> licenseQuotaAspect.checkProjectQuota(joinPoint));
    }

    @Test
    @DisplayName("Project quota check - exceeded limit")
    void checkProjectQuota_exceededLimit() {
        Long creatorId = 1L;
        Long orgId = 10L;
        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setOrganizationId(orgId);

        User user = new User();
        user.setId(creatorId);
        user.setOrganizationId(orgId);

        License license = new License();
        license.setPlanType("FREE");
        license.setStatus("ACTIVE");

        when(joinPoint.getArgs()).thenReturn(new Object[]{request, creatorId});
        when(permissionService.isSuperAdmin(creatorId)).thenReturn(false);
        when(userService.getById(creatorId)).thenReturn(user);
        when(licenseService.ensureTrialLicense(eq(orgId), any())).thenReturn(license);
        when(projectMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(5L);

        BusinessException exception = assertThrows(BusinessException.class, 
                () -> licenseQuotaAspect.checkProjectQuota(joinPoint));
        assertEquals(ResultCode.OPERATION_FAILED.getCode(), exception.getCode());
        assertTrue(exception.getMessage().contains("项目数已达当前套餐配额上限"));
    }

    @Test
    @DisplayName("License invalid status - throw Forbidden")
    void checkQuota_invalidStatus() {
        Long creatorId = 1L;
        Long orgId = 10L;
        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setOrganizationId(orgId);

        User user = new User();
        user.setId(creatorId);
        user.setOrganizationId(orgId);

        License license = new License();
        license.setPlanType("FREE");
        license.setStatus("EXPIRED");

        when(joinPoint.getArgs()).thenReturn(new Object[]{request, creatorId});
        when(permissionService.isSuperAdmin(creatorId)).thenReturn(false);
        when(userService.getById(creatorId)).thenReturn(user);
        when(licenseService.ensureTrialLicense(eq(orgId), any())).thenReturn(license);

        BusinessException exception = assertThrows(BusinessException.class, 
                () -> licenseQuotaAspect.checkProjectQuota(joinPoint));
        assertEquals(ResultCode.FORBIDDEN.getCode(), exception.getCode());
        assertTrue(exception.getMessage().contains("组织许可证状态不可用"));
    }

    @Test
    @DisplayName("Document quota check - exceeded limit")
    void checkDocumentQuota_exceededLimit() {
        Long projectId = 100L;
        Long orgId = 10L;
        CreateDocumentRequest request = new CreateDocumentRequest();
        Long creatorId = 1L;

        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(orgId);

        License license = new License();
        license.setPlanType("FREE");
        license.setStatus("ACTIVE");

        when(joinPoint.getArgs()).thenReturn(new Object[]{projectId, request, creatorId});
        when(projectMapper.selectById(projectId)).thenReturn(project);
        when(licenseService.ensureTrialLicense(eq(orgId), any())).thenReturn(license);
        
        List<Project> projects = List.of(project);
        when(projectMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(projects);
        when(documentMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(50L);

        BusinessException exception = assertThrows(BusinessException.class, 
                () -> licenseQuotaAspect.checkDocumentQuota(joinPoint));
        assertEquals(ResultCode.OPERATION_FAILED.getCode(), exception.getCode());
        assertTrue(exception.getMessage().contains("文档数已达当前套餐配额上限"));
    }

    @Test
    @DisplayName("Task quota check - exceeded limit")
    void checkTaskQuota_exceededLimit() {
        Long projectId = 100L;
        Long orgId = 10L;
        Task task = new Task();
        task.setProjectId(projectId);

        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(orgId);

        License license = new License();
        license.setPlanType("TRIAL");
        license.setStatus("ACTIVE");

        when(joinPoint.getArgs()).thenReturn(new Object[]{task});
        when(projectMapper.selectById(projectId)).thenReturn(project);
        when(licenseService.ensureTrialLicense(eq(orgId), any())).thenReturn(license);

        List<Project> projects = List.of(project);
        when(projectMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(projects);
        when(taskMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(200L);

        BusinessException exception = assertThrows(BusinessException.class, 
                () -> licenseQuotaAspect.checkTaskQuota(joinPoint));
        assertEquals(ResultCode.OPERATION_FAILED.getCode(), exception.getCode());
        assertTrue(exception.getMessage().contains("任务数已达当前套餐配额上限"));
    }
}
