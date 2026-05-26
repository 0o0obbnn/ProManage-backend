package com.promanage.api.serialization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.dto.response.UserResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SensitiveSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("UserResponse 序列化应对邮箱和手机号脱敏")
    void shouldMaskSensitiveFieldsOnUserResponse() throws Exception {
        UserResponse userResponse = UserResponse.builder()
                .id(1L)
                .username("tester")
                .email("tester@example.com")
                .phone("13800138000")
                .lastLoginIp("192.168.1.100")
                .build();

        String json = objectMapper.writeValueAsString(userResponse);

        assertTrue(json.contains("\"email\":\"t***@e***.com\""));
        assertTrue(json.contains("\"phone\":\"138****8000\""));
        assertTrue(json.contains("\"lastLoginIp\":\"192.168.*.*\""));
    }
}
