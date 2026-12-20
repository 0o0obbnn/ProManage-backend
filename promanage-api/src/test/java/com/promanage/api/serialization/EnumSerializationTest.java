package com.promanage.api.serialization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.dto.request.CreateTaskRequest;
import com.promanage.api.dto.request.CreateTestCaseRequest;
import com.promanage.api.dto.request.UpdateProjectRequest;
import com.promanage.api.dto.request.UserUpdateStatusRequest;
import com.promanage.api.dto.response.ChangeRequestResponse;
import com.promanage.api.dto.response.DocumentResponse;
import com.promanage.api.dto.response.TestCaseResponse;
import com.promanage.api.dto.response.UserResponse;
import com.promanage.common.enums.Priority;
import com.promanage.common.enums.ProjectStatus;
import com.promanage.common.enums.Severity;
import com.promanage.common.enums.TaskStatus;
import com.promanage.common.enums.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 证明 API 层响应 DTO 的枚举字段序列化为 String (UPPER_SNAKE) 而非 Integer（M2-07a）。
 */
@DisplayName("Response DTO 枚举字段序列化为 String")
class EnumSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("UserStatus 字符串往返序列化")
    void userStatusStringRoundTrip() throws Exception {
        for (UserStatus status : UserStatus.values()) {
            String json = objectMapper.writeValueAsString(status);
            assertThat(json).isEqualTo("\"" + status.getApiValue() + "\"");
            assertThat(objectMapper.readValue(json, UserStatus.class)).isEqualTo(status);
        }
    }

    @Test
    @DisplayName("TestCaseResponse.severity 序列化为 String 而非 Integer")
    void testCaseResponseSeverityIsString() throws Exception {
        TestCaseResponse response = TestCaseResponse.builder()
                .id(1L)
                .severity(Severity.MAJOR)
                .build();

        String json = objectMapper.writeValueAsString(response);

        assertTrue(json.contains("\"severity\":\"MAJOR\""), "severity 必须为 String: " + json);
        assertFalse(json.contains("\"severity\":3"), "severity 不得为 Integer: " + json);
    }

    @Test
    @DisplayName("ChangeRequestResponse.priority 序列化为 String 而非 Integer")
    void changeRequestResponsePriorityIsString() throws Exception {
        ChangeRequestResponse response = ChangeRequestResponse.builder()
                .id(1L)
                .priority(Priority.HIGH)
                .build();

        String json = objectMapper.writeValueAsString(response);

        assertTrue(json.contains("\"priority\":\"HIGH\""), "priority 必须为 String: " + json);
        assertFalse(json.contains("\"priority\":3"), "priority 不得为 Integer: " + json);
    }

    @Test
    @DisplayName("DocumentResponse.priority 序列化为 String 而非 Integer")
    void documentResponsePriorityIsString() throws Exception {
        DocumentResponse response = DocumentResponse.builder()
                .id(1L)
                .priority(Priority.URGENT)
                .build();

        String json = objectMapper.writeValueAsString(response);

        assertTrue(json.contains("\"priority\":\"URGENT\""), "priority 必须为 String: " + json);
        assertFalse(json.contains("\"priority\":4"), "priority 不得为 Integer: " + json);
    }

    @Test
    @DisplayName("UserResponse.status 序列化为 String 而非 Integer")
    void userResponseStatusIsString() throws Exception {
        UserResponse response = UserResponse.builder()
                .id(1L)
                .status(UserStatus.ACTIVE)
                .build();

        String json = objectMapper.writeValueAsString(response);

        assertTrue(json.contains("\"status\":\"ACTIVE\""), "status 必须为 String: " + json);
        assertFalse(json.contains("\"status\":1"), "status 不得为 Integer: " + json);
    }

    // ===== 请求 DTO 反序列化：String → enum（M2-07a part 2）=====

    @Test
    @DisplayName("CreateTaskRequest 接受 String status/priority 反序列化为枚举")
    void createTaskRequestDeserializesStringEnums() throws Exception {
        String json = "{\"title\":\"x\",\"status\":\"IN_PROGRESS\",\"priority\":\"HIGH\"}";
        CreateTaskRequest request = objectMapper.readValue(json, CreateTaskRequest.class);
        assertThat(request.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(request.getPriority()).isEqualTo(Priority.HIGH);
    }

    @Test
    @DisplayName("CreateTestCaseRequest 接受 String priority/severity 反序列化为枚举")
    void createTestCaseRequestDeserializesStringEnums() throws Exception {
        String json = "{\"priority\":\"URGENT\",\"severity\":\"CRITICAL\"}";
        CreateTestCaseRequest request = objectMapper.readValue(json, CreateTestCaseRequest.class);
        assertThat(request.getPriority()).isEqualTo(Priority.URGENT);
        assertThat(request.getSeverity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    @DisplayName("UpdateProjectRequest 接受 String status 反序列化为枚举")
    void updateProjectRequestDeserializesStringStatus() throws Exception {
        String json = "{\"status\":\"ACTIVE\"}";
        UpdateProjectRequest request = objectMapper.readValue(json, UpdateProjectRequest.class);
        assertThat(request.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
    }

    @Test
    @DisplayName("UserUpdateStatusRequest 接受 String status 反序列化为枚举")
    void userUpdateStatusRequestDeserializesStringStatus() throws Exception {
        String json = "{\"status\":\"LOCKED\"}";
        UserUpdateStatusRequest request = objectMapper.readValue(json, UserUpdateStatusRequest.class);
        assertThat(request.getStatus()).isEqualTo(UserStatus.LOCKED);
    }
}
