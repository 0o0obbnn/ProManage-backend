package com.promanage.api.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.dto.request.LoginRequest;
import com.promanage.api.dto.request.RegisterRequest;
import com.promanage.service.dto.request.CreatePermissionRequest;
import com.promanage.api.dto.request.CreateTestCaseRequest;
import com.promanage.api.dto.request.UserCreateRequest;
import com.promanage.api.support.IntegrationTestDataSeeder;
import com.promanage.common.domain.Result;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API控制器集成测试
 * <p>
 * 测试各个控制器之间的交互和完整的API流程
 * </p>
 *
 * @author ProManage Team
 * @date 2025-10-08
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Transactional
@DisplayName("API控制器集成测试")
@EnabledIfSystemProperty(named = "run.integration.tests", matches = "true")
class ControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IntegrationTestDataSeeder testDataSeeder;

    private String authToken;
    private IntegrationTestDataSeeder.SeededUsers seededUsers;

    @BeforeEach
    void setUp() {
        seededUsers = testDataSeeder.seedUsers();
    }

    @Test
    @DisplayName("完整API流程测试 - 用户登录到权限管理")
    void testCompleteApiFlow() throws Exception {
        // 1. 用户注册
        String suffix = nextSuffix();
        String username = "ituser_" + suffix;
        String email = "ituser_" + suffix + "@promanage.local";

        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setUsername(username);
        registerRequest.setPassword(IntegrationTestDataSeeder.PASSWORD);
        registerRequest.setConfirmPassword(IntegrationTestDataSeeder.PASSWORD);
        registerRequest.setEmail(email);
        registerRequest.setRealName("测试用户");

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value(username));

        // 2. 用户登录
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setEmail(email);
        loginRequest.setPassword(IntegrationTestDataSeeder.PASSWORD);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").exists())
                .andReturn();

        // 提取认证令牌
        String responseContent = loginResult.getResponse().getContentAsString();
        Result<?> loginResultData = objectMapper.readValue(responseContent, Result.class);
        Map<String, Object> dataMap = objectMapper.convertValue(loginResultData.getData(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        authToken = (String) dataMap.get("token");

        // 3. 创建权限
        authToken = loginAndGetToken(seededUsers.adminEmail(), seededUsers.adminPassword());

        CreatePermissionRequest permissionRequest = new CreatePermissionRequest();
        permissionRequest.setPermissionName("文档管理");
        permissionRequest.setPermissionCode("document:manage:" + suffix);
        permissionRequest.setType("api");
        permissionRequest.setUrl("/api/documents");
        permissionRequest.setMethod("POST");

        mockMvc.perform(post("/api/v1/permissions")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(permissionRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 4. 获取权限列表
        mockMvc.perform(get("/api/v1/permissions")
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());

        // 5. 获取当前用户信息
        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("codex_it_admin"));

        // 6. 用户登出
        mockMvc.perform(post("/api/v1/auth/logout")
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("测试用例管理API流程测试")
    void testTestCaseManagementApiFlow() throws Exception {
        // 1. 先登录获取令牌
        authToken = loginAndGetToken(seededUsers.adminEmail(), seededUsers.adminPassword());
        Long projectId = createProjectAndGetId("TESTCASE");

        // 2. 创建测试用例
        CreateTestCaseRequest createRequest = new CreateTestCaseRequest();
        createRequest.setProjectId(projectId);
        createRequest.setTitle("登录功能测试");
        createRequest.setDescription("验证用户登录功能");
        createRequest.setPreconditions("用户已注册");
        createRequest.setSteps("1. 打开登录页面\n2. 输入邮箱密码\n3. 点击登录按钮");
        createRequest.setExpectedResult("登录成功，跳转到主页");
        createRequest.setType("FUNCTIONAL");
        createRequest.setPriority(com.promanage.common.enums.Priority.LOW);

        MvcResult createResult = mockMvc.perform(post("/api/v1/test-cases")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();

        // 提取测试用例ID
        String createResponseContent = createResult.getResponse().getContentAsString();
        Result<?> createResultData = objectMapper.readValue(createResponseContent, Result.class);
        Map<String, Object> createDataMap = objectMapper.convertValue(createResultData.getData(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        Long testCaseId = ((Number) createDataMap.get("id")).longValue();

        // 3. 获取测试用例详情
        mockMvc.perform(get("/api/v1/test-cases/" + testCaseId)
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("登录功能测试"));

        // 4. 获取项目测试用例列表
        mockMvc.perform(get("/api/v1/test-cases")
                .header("Authorization", "Bearer " + authToken)
                .param("projectId", String.valueOf(projectId))
                .param("page", "1")
                .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list").isArray());

        // 5. 执行测试用例
        mockMvc.perform(post("/api/v1/test-cases/" + testCaseId + "/execute")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"result\":\"PASS\",\"actualResult\":\"登录成功\",\"notes\":\"测试通过\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 6. 获取测试用例统计
        mockMvc.perform(get("/api/v1/test-cases/statistics")
                .header("Authorization", "Bearer " + authToken)
                .param("projectId", String.valueOf(projectId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalCount").exists());
    }

    @Test
    @DisplayName("用户管理API流程测试")
    void testUserManagementApiFlow() throws Exception {
        // 1. 使用管理员账户登录
        authToken = loginAndGetToken(seededUsers.adminEmail(), seededUsers.adminPassword());
        String suffix = nextSuffix();

        // 2. 创建新用户
        UserCreateRequest createUserRequest = new UserCreateRequest();
        createUserRequest.setUsername("newuser_" + suffix);
        createUserRequest.setPassword("UserIt@2026");
        createUserRequest.setEmail("newuser_" + suffix + "@promanage.local");
        createUserRequest.setRealName("新用户");
        createUserRequest.setPosition("测试工程师");

        MvcResult createResult = mockMvc.perform(post("/api/v1/users")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createUserRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();

        // 提取用户ID
        String createResponseContent = createResult.getResponse().getContentAsString();
        Result<?> createResultData = objectMapper.readValue(createResponseContent, Result.class);
        Map<String, Object> userDataMap = objectMapper.convertValue(createResultData.getData(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        Long userId = ((Number) userDataMap.get("id")).longValue();

        // 3. 获取用户详情
        mockMvc.perform(get("/api/v1/users/" + userId)
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("newuser_" + suffix));

        // 4. 获取用户列表
        mockMvc.perform(get("/api/v1/users")
                .header("Authorization", "Bearer " + authToken)
                .param("page", "1")
                .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list").isArray());

        // 5. 更新用户状态
        mockMvc.perform(put("/api/v1/users/" + userId + "/status")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 6. 分配角色
        mockMvc.perform(post("/api/v1/users/" + userId + "/roles/" + seededUsers.projectMemberRoleId())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("权限验证测试")
    void testPermissionValidation() throws Exception {
        // 1. 使用普通用户登录
        authToken = loginAndGetToken(seededUsers.normalEmail(), seededUsers.normalPassword());
        String suffix = nextSuffix();

        // 2. 尝试访问管理员权限的API（应该失败）
        mockMvc.perform(post("/api/v1/users")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "username": "blocked_%s",
                          "password": "UserIt@2026",
                          "email": "blocked_%s@promanage.local",
                          "realName": "Blocked User"
                        }
                        """.formatted(suffix, suffix)))
                .andExpect(status().isForbidden());

        // 3. 尝试访问无权限的API（应该失败）
        mockMvc.perform(delete("/api/v1/users/1")
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isForbidden());

        // 4. 访问有权限的API（应该成功）
        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer " + authToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    /**
     * 登录并获取认证令牌
     */
    private String loginAndGetToken(String email, String password) throws Exception {
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setEmail(email);
        loginRequest.setPassword(password);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").exists())
                .andReturn();

        String responseContent = result.getResponse().getContentAsString();
        Result<?> loginResult = objectMapper.readValue(responseContent, Result.class);
        Map<String, Object> tokenDataMap = objectMapper.convertValue(loginResult.getData(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        return (String) tokenDataMap.get("token");
    }

    private Long createProjectAndGetId(String prefix) throws Exception {
        Map<String, Object> request = Map.of(
                "name", "Integration " + prefix + " Project",
                "code", nextProjectCode(prefix),
                "description", "Project created by integration test",
                "startDate", LocalDate.now().toString(),
                "type", "WEB",
                "color", "#1890FF");

        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").exists())
                .andReturn();

        return extractDataId(result);
    }

    private Long extractDataId(MvcResult result) throws Exception {
        String responseContent = result.getResponse().getContentAsString();
        Result<?> response = objectMapper.readValue(responseContent, Result.class);
        Map<String, Object> dataMap = objectMapper.convertValue(response.getData(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        return ((Number) dataMap.get("id")).longValue();
    }

    private String nextProjectCode(String prefix) {
        return ("IT_" + prefix + "_" + nextSuffix()).toUpperCase();
    }

    private String nextSuffix() {
        long value = System.nanoTime();
        StringBuilder suffix = new StringBuilder();
        do {
            suffix.append((char) ('a' + Long.remainderUnsigned(value, 26)));
            value = Long.divideUnsigned(value, 26);
        } while (value != 0 && suffix.length() < 12);
        return suffix.toString();
    }
}
