package com.promanage.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.controller.ChangeRequestController;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IChangeRequestService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.ChangeRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Layer A7 — 回滚计划等孤立字段后端落地测试.
 * <p>
 * 前端 ChangeFormModal 收集 rollbackPlan / testStrategy / impactAnalysis / type，
 * 但后端实体与 DTO 缺失这些字段导致数据被静默丢弃。本测试验证这些字段在
 * 创建→响应的完整往返中不再丢失。
 * </p>
 *
 * <p>采用 standalone MockMvc + Mockito（与 {@code ChangeRequestControllerTest} 同款轻量方案），
 * 避免 Testcontainers / 全量 Spring 上下文的重量级启动成本，专注于契约往返验证。</p>
 *
 * @author ProManage Team
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeRequest - rollbackPlan/testStrategy/impactAnalysis/type 往返 (Layer A7)")
class ChangeRequestRollbackPlanTest {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private IChangeRequestService changeRequestService;

    @Mock
    private IUserService userService;

    @Mock
    private com.promanage.service.IPermissionService permissionService;

    @InjectMocks
    private ChangeRequestController changeRequestController;

    private static final Long PROJECT_ID = 7L;
    private static final Long USER_ID = 100L;
    private static final Long CR_ID = 1L;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(changeRequestController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    /**
     * 构造一个携带全部新字段的创建请求体。
     */
    private String createRequestBody() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "升级数据库到 PostgreSQL 16");
        body.put("description", "将生产数据库从 PG14 升级至 PG16");
        body.put("reason", "需要使用 PG16 的新特性");
        body.put("rollbackPlan", "回滚步骤：1.恢复 pg_dump 备份 2.切换 DNS 指向旧实例");
        body.put("testStrategy", "在预发环境完整演练升级+回滚流程，通过后再上生产");
        body.put("impactAnalysis", "影响核心交易链路，需在低峰期执行");
        body.put("changeType", "DATABASE");
        return objectMapper.writeValueAsString(body);
    }

    @Test
    @DisplayName("创建变更请求时，rollbackPlan/testStrategy/impactAnalysis/changeType 应写入实体")
    void create_shouldMapNewFieldsToEntity() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStaticSecurity()) {
            when(permissionService.isProjectMember(USER_ID, PROJECT_ID))
                    .thenReturn(true);
            when(changeRequestService.createChangeRequest(any(ChangeRequest.class)))
                    .thenReturn(CR_ID);
            // 回读时返回一个带新字段的实体，验证往返
            when(changeRequestService.getChangeRequestById(CR_ID))
                    .thenReturn(buildPersistedChangeRequest());
            when(changeRequestService.getChangeRequestCommentCount(CR_ID)).thenReturn(0);
            when(changeRequestService.getChangeRequestImpactCount(CR_ID)).thenReturn(0);

            mockMvc.perform(post("/api/v1/projects/{projectId}/change-requests", PROJECT_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createRequestBody()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));

            // 捕获写入实体的对象，验证四个字段未被丢弃
            ArgumentCaptor<ChangeRequest> captor = ArgumentCaptor.forClass(ChangeRequest.class);
            verify(changeRequestService).createChangeRequest(captor.capture());
            ChangeRequest saved = captor.getValue();
            assertEquals("回滚步骤：1.恢复 pg_dump 备份 2.切换 DNS 指向旧实例", saved.getRollbackPlan(),
                    "rollbackPlan 必须从请求映射到实体");
            assertEquals("在预发环境完整演练升级+回滚流程，通过后再上生产", saved.getTestStrategy(),
                    "testStrategy 必须从请求映射到实体");
            assertEquals("影响核心交易链路，需在低峰期执行", saved.getImpactAnalysis(),
                    "impactAnalysis 必须从请求映射到实体");
            assertEquals("DATABASE", saved.getChangeType(),
                    "changeType 必须从请求映射到实体");
        }
    }

    @Test
    @DisplayName("查询变更请求时，响应应回显 rollbackPlan/testStrategy/impactAnalysis/changeType")
    void create_responseShouldEchoNewFields() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStaticSecurity()) {
            when(permissionService.isProjectMember(USER_ID, PROJECT_ID))
                    .thenReturn(true);
            when(changeRequestService.createChangeRequest(any(ChangeRequest.class)))
                    .thenReturn(CR_ID);
            when(changeRequestService.getChangeRequestById(CR_ID))
                    .thenReturn(buildPersistedChangeRequest());
            when(changeRequestService.getChangeRequestCommentCount(CR_ID)).thenReturn(0);
            when(changeRequestService.getChangeRequestImpactCount(CR_ID)).thenReturn(0);

            mockMvc.perform(post("/api/v1/projects/{projectId}/change-requests", PROJECT_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createRequestBody()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.rollbackPlan")
                            .value("回滚步骤：1.恢复 pg_dump 备份 2.切换 DNS 指向旧实例"))
                    .andExpect(jsonPath("$.data.testStrategy")
                            .value("在预发环境完整演练升级+回滚流程，通过后再上生产"))
                    .andExpect(jsonPath("$.data.impactAnalysis")
                            .value("影响核心交易链路，需在低峰期执行"))
                    .andExpect(jsonPath("$.data.changeType").value("DATABASE"));
        }
    }

    // =========================================================================
    // helpers
    // =========================================================================

    private MockedStatic<SecurityUtils> mockStaticSecurity() {
        MockedStatic<SecurityUtils> securityUtils = org.mockito.Mockito.mockStatic(SecurityUtils.class);
        securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(USER_ID));
        return securityUtils;
    }

    /**
     * 模拟持久化后回读到的实体（带新字段），用于验证响应映射。
     */
    private ChangeRequest buildPersistedChangeRequest() {
        ChangeRequest cr = new ChangeRequest();
        cr.setId(CR_ID);
        cr.setProjectId(PROJECT_ID);
        cr.setTitle("升级数据库到 PostgreSQL 16");
        cr.setDescription("将生产数据库从 PG14 升级至 PG16");
        cr.setReason("需要使用 PG16 的新特性");
        cr.setStatus("DRAFT");
        cr.setRequesterId(USER_ID);
        cr.setRollbackPlan("回滚步骤：1.恢复 pg_dump 备份 2.切换 DNS 指向旧实例");
        cr.setTestStrategy("在预发环境完整演练升级+回滚流程，通过后再上生产");
        cr.setImpactAnalysis("影响核心交易链路，需在低峰期执行");
        cr.setChangeType("DATABASE");
        return cr;
    }
}
