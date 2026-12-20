package com.promanage.api;

import com.promanage.api.dto.request.AddProjectMemberRequest;
import com.promanage.api.dto.request.LoginRequest;
import com.promanage.api.support.IntegrationTestDataSeeder;
import com.promanage.dto.ProjectRequest;
import com.promanage.common.domain.Result;
import com.promanage.common.result.PageResult;
import com.promanage.dto.ProjectStatsDTO;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.dto.ProjectMemberDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.AfterEach;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integration")
@EnabledIfSystemProperty(named = "run.integration.tests", matches = "true")
public class ProjectIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private IntegrationTestDataSeeder testDataSeeder;

    private String baseUrl;
    private String token;
    private IntegrationTestDataSeeder.SeededUsers seededUsers;
    private final List<Long> createdProjectIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        baseUrl = "http://localhost:" + port + "/api/v1";
        seededUsers = testDataSeeder.seedUsers();

        // 登录获取token
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setEmail(seededUsers.adminEmail());
        loginRequest.setPassword(seededUsers.adminPassword());
        ResponseEntity<Result<Map<String, Object>>> response = restTemplate.exchange(
                baseUrl + "/auth/login",
                HttpMethod.POST,
                new HttpEntity<>(loginRequest),
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {}
        );
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        Map<String, Object> data = response.getBody().getData();
        token = (String) data.get("token");
    }

    private HttpHeaders getHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        return headers;
    }

    @AfterEach
    void cleanup() {
        for (Long projectId : createdProjectIds) {
            try {
                restTemplate.exchange(
                        baseUrl + "/projects/" + projectId,
                        HttpMethod.DELETE,
                        new HttpEntity<>(getHeaders()),
                        new ParameterizedTypeReference<Result<Void>>() {}
                );
            } catch (Exception e) {
                // best-effort cleanup
            }
        }
        createdProjectIds.clear();
    }

    @Test
    @DisplayName("创建、获取、更新和删除项目")
    void shouldCreateReadUpdateDeleteProject() {
        // 1. 创建项目
        String projectCode = nextProjectCode("CRUD");
        ProjectRequest createRequest = newProjectRequest("集成测试项目", projectCode);
        createRequest.setDescription("这是一个集成测试项目");

        HttpEntity<ProjectRequest> createEntity = new HttpEntity<>(createRequest, getHeaders());
        ResponseEntity<Result<Map<String, Object>>> createResponse = restTemplate.exchange(baseUrl + "/projects", HttpMethod.POST, createEntity, new ParameterizedTypeReference<Result<Map<String, Object>>>() {});
        assertThat(createResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(createResponse.getBody().getData()).isNotNull();
        Long projectId = toLong(createResponse.getBody().getData().get("id"));
        createdProjectIds.add(projectId);


        // 2. 获取项目
        HttpEntity<Void> getEntity = new HttpEntity<>(getHeaders());
        ResponseEntity<Result<Map<String, Object>>> getResponse = restTemplate.exchange(baseUrl + "/projects/" + projectId, HttpMethod.GET, getEntity, new ParameterizedTypeReference<Result<Map<String, Object>>>() {});
        assertThat(getResponse.getStatusCode().is2xxSuccessful()).isTrue();
        Map<String, Object> projectMap = getResponse.getBody().getData();
        assertThat(projectMap.get("name")).isEqualTo("集成测试项目");
        assertThat(projectMap.get("code")).isEqualTo(projectCode);

        // 3. 更新项目
        ProjectRequest updateRequest = new ProjectRequest();
        updateRequest.setName("更新后的集成测试项目");
        HttpEntity<ProjectRequest> updateEntity = new HttpEntity<>(updateRequest, getHeaders());
        ResponseEntity<Result<Object>> updateResponse = restTemplate.exchange(baseUrl + "/projects/" + projectId, HttpMethod.PUT, updateEntity, new ParameterizedTypeReference<Result<Object>>() {});
        assertThat(updateResponse.getStatusCode().is2xxSuccessful()).isTrue();

        // 验证更新
        ResponseEntity<Result<Map<String, Object>>> getAfterUpdateResponse = restTemplate.exchange(baseUrl + "/projects/" + projectId, HttpMethod.GET, getEntity, new ParameterizedTypeReference<Result<Map<String, Object>>>() {});
        Map<String, Object> updatedProjectMap = getAfterUpdateResponse.getBody().getData();
        assertThat(updatedProjectMap.get("name")).isEqualTo("更新后的集成测试项目");

        // 4. 删除项目
        ResponseEntity<Result<Void>> deleteResponse = restTemplate.exchange(baseUrl + "/projects/" + projectId, HttpMethod.DELETE, getEntity, new ParameterizedTypeReference<Result<Void>>() {});
        assertThat(deleteResponse.getStatusCode().is2xxSuccessful()).isTrue();

        // 验证删除
        ResponseEntity<Result<Map<String, Object>>> getAfterDeleteResponse = restTemplate.exchange(baseUrl + "/projects/" + projectId, HttpMethod.GET, getEntity, new ParameterizedTypeReference<Result<Map<String, Object>>>() {});
        assertThat(getAfterDeleteResponse.getStatusCode().is4xxClientError()
                || (getAfterDeleteResponse.getBody() != null && !Integer.valueOf(200).equals(getAfterDeleteResponse.getBody().getCode())))
                .isTrue();
    }

    @Test
    @DisplayName("集成测试 - 获取项目统计信息")
    public void testGetProjectStats() {
        // 创建项目以进行测试
        ProjectRequest createRequest = newProjectRequest("Stats Test Project", nextProjectCode("STATS"));
        createRequest.setDescription("Project for testing stats");
        Long projectId = createProjectAndGetId(createRequest);

        // 调用统计接口
        ResponseEntity<Result<ProjectStatsDTO>> statsResponse = restTemplate.exchange(
                baseUrl + "/projects/{id}/stats",
                HttpMethod.GET,
                new HttpEntity<>(getHeaders()),
                new ParameterizedTypeReference<Result<ProjectStatsDTO>>() {},
                projectId
        );

        assertThat(statsResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(statsResponse.getBody()).isNotNull();
        assertThat(statsResponse.getBody().getData()).isNotNull();
        // 初始项目应没有任务、文档等
        assertThat(statsResponse.getBody().getData().getTotalTasks()).isZero();
    }

    @Test
    @DisplayName("集成测试 - 归档和取消归档项目")
    public void testArchiveAndUnarchiveProject() {
        // 创建项目
        ProjectRequest createRequest = newProjectRequest("Archive Test Project", nextProjectCode("ARCHIVE"));
        Long projectId = createProjectAndGetId(createRequest);

        // 归档项目
        ResponseEntity<Result<Void>> archiveResponse = restTemplate.exchange(
                baseUrl + "/projects/{id}/archive",
                HttpMethod.POST,
                new HttpEntity<>(getHeaders()),
                new ParameterizedTypeReference<Result<Void>>() {},
                projectId
        );
        assertThat(archiveResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        // 验证项目状态是否为已归档 (status=3)
        ResponseEntity<Result<Map<String, Object>>> getArchivedResponse = getProjectMap(projectId);
        assertThat(getArchivedResponse.getBody().getData().get("status")).isEqualTo("ARCHIVED");


        // 取消归档项目
        ResponseEntity<Result<Void>> unarchiveResponse = restTemplate.exchange(
                baseUrl + "/projects/{id}/restore",
                HttpMethod.POST,
                new HttpEntity<>(getHeaders()),
                new ParameterizedTypeReference<Result<Void>>() {},
                projectId
        );
        assertThat(unarchiveResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        // 验证项目状态是否已恢复 (status=0)
        ResponseEntity<Result<Map<String, Object>>> getUnarchivedResponse = getProjectMap(projectId);
        assertThat(getUnarchivedResponse.getBody().getData().get("status")).isEqualTo("ACTIVE");
    }


    @Test
    @DisplayName("集成测试 - 获取项目活动")
    public void testGetProjectActivities() {
        // 创建项目
        ProjectRequest createRequest = newProjectRequest("Activity Test Project", nextProjectCode("ACTIVITY"));
        Long projectId = createProjectAndGetId(createRequest);

        // 添加一个成员以产生活动记录
        AddProjectMemberRequest memberRequest = new AddProjectMemberRequest();
        memberRequest.setProjectId(projectId);
        memberRequest.setUserId(seededUsers.normalUserId());
        memberRequest.setRoleId(seededUsers.projectMemberRoleId());
        restTemplate.exchange(
                baseUrl + "/projects/{id}/members",
                HttpMethod.POST,
                new HttpEntity<>(memberRequest, getHeaders()),
                new ParameterizedTypeReference<Result<Void>>() {},
                projectId
        );

        // 获取活动列表
        ResponseEntity<Result<PageResult<ProjectActivity>>> activityResponse = restTemplate.exchange(
                baseUrl + "/projects/{id}/activities",
                HttpMethod.GET,
                new HttpEntity<>(getHeaders()),
                new ParameterizedTypeReference<Result<PageResult<ProjectActivity>>>() {},
                projectId
        );

        assertThat(activityResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(activityResponse.getBody()).isNotNull();
        assertThat(activityResponse.getBody().getData().getList()).isNotEmpty();
        assertThat(activityResponse.getBody().getData().getList().get(0).getActivityType()).isEqualTo("MEMBER_ADDED");
    }


    @Test
    @DisplayName("集成测试 - 获取项目成员 - 分页和过滤")
    public void testGetProjectMembersWithFilter() {
        // 创建项目并添加成员
        ProjectRequest createRequest = newProjectRequest("Member Filter Test Project", nextProjectCode("MEMBER"));
        Long projectId = createProjectAndGetId(createRequest);

        AddProjectMemberRequest memberRequest = new AddProjectMemberRequest();
        memberRequest.setProjectId(projectId);
        memberRequest.setUserId(seededUsers.normalUserId());
        memberRequest.setRoleId(seededUsers.projectMemberRoleId());
        restTemplate.exchange(baseUrl + "/projects/{id}/members", HttpMethod.POST, new HttpEntity<>(memberRequest, getHeaders()), Void.class, projectId);


        // 按角色ID过滤获取成员列表
        ResponseEntity<Result<PageResult<ProjectMemberDTO>>> memberResponse = restTemplate.exchange(
                baseUrl + "/projects/{id}/members?roleId=" + seededUsers.projectMemberRoleId(),
                HttpMethod.GET,
                new HttpEntity<>(getHeaders()),
                new ParameterizedTypeReference<Result<PageResult<ProjectMemberDTO>>>() {},
                projectId
        );

        assertThat(memberResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(memberResponse.getBody()).isNotNull();
        assertThat(memberResponse.getBody().getData().getList()).isNotEmpty();
        assertThat(memberResponse.getBody().getData().getList().get(0).getRoleId()).isEqualTo(seededUsers.projectMemberRoleId());
    }


    private Long createProjectAndGetId(ProjectRequest request) {
        ResponseEntity<Result<Map<String, Object>>> response = restTemplate.exchange(
                baseUrl + "/projects",
                HttpMethod.POST,
                new HttpEntity<>(request, getHeaders()),
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {}
        );
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).isNotNull();
        Long projectId = toLong(response.getBody().getData().get("id"));
        createdProjectIds.add(projectId);
        return projectId;
    }

    private ProjectRequest newProjectRequest(String name, String code) {
        ProjectRequest request = new ProjectRequest();
        request.setName(name);
        request.setCode(code);
        request.setOwnerId(seededUsers.adminUserId());
        request.setStartDate(LocalDate.now());
        request.setType("WEB");
        request.setColor("#1890FF");
        return request;
    }

    private String nextProjectCode(String prefix) {
        String suffix = Long.toUnsignedString(System.nanoTime(), 36).toUpperCase();
        return ("IT_" + prefix + "_" + suffix).substring(0, Math.min(50, ("IT_" + prefix + "_" + suffix).length()));
    }

    private Long toLong(Object value) {
        return ((Number) value).longValue();
    }

    private ResponseEntity<Result<Map<String, Object>>> getProjectMap(Long projectId) {
        return restTemplate.exchange(
                baseUrl + "/projects/{id}",
                HttpMethod.GET,
                new HttpEntity<>(getHeaders()),
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {},
                projectId
        );
    }

}
