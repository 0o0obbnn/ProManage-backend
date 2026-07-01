package com.promanage.common.enums;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Severity 枚举序列化/反序列化 + getByCode 映射测试（M2-07a）。
 */
@DisplayName("Severity 枚举 (API String 序列化)")
class SeverityTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("@JsonValue 序列化为 UPPER_SNAKE 字符串")
    void shouldSerializeAsString() throws Exception {
        assertThat(objectMapper.writeValueAsString(Severity.MAJOR)).isEqualTo("\"MAJOR\"");
        assertThat(objectMapper.writeValueAsString(Severity.TRIVIAL)).isEqualTo("\"TRIVIAL\"");
        assertThat(objectMapper.writeValueAsString(Severity.BLOCKER)).isEqualTo("\"BLOCKER\"");
        assertThat(objectMapper.writeValueAsString(Severity.CRITICAL)).isEqualTo("\"CRITICAL\"");
    }

    @Test
    @DisplayName("@JsonCreator 反序列化字符串为枚举")
    void shouldDeserializeFromString() throws Exception {
        assertThat(objectMapper.readValue("\"MINOR\"", Severity.class)).isEqualTo(Severity.MINOR);
        assertThat(objectMapper.readValue("\"critical\"", Severity.class)).isEqualTo(Severity.CRITICAL);
        assertThat(objectMapper.readValue("\"BLOCKER\"", Severity.class)).isEqualTo(Severity.BLOCKER);
    }

    @Test
    @DisplayName("getByCode 映射：4→CRITICAL (非 BLOCKER)，1→TRIVIAL，null→null")
    void shouldMapCodeToEnum() {
        assertThat(Severity.getByCode(4)).isEqualTo(Severity.CRITICAL);
        assertThat(Severity.getByCode(1)).isEqualTo(Severity.TRIVIAL);
        assertThat(Severity.getByCode(2)).isEqualTo(Severity.MINOR);
        assertThat(Severity.getByCode(3)).isEqualTo(Severity.MAJOR);
        assertThat(Severity.getByCode(null)).isNull();
        assertThat(Severity.getByCode(99)).isNull();
    }

    @Test
    @DisplayName("BLOCKER 与 CRITICAL 共享 DB code 4")
    void blockerAndCriticalShareCode4() {
        assertThat(Severity.BLOCKER.getCode()).isEqualTo(4);
        assertThat(Severity.CRITICAL.getCode()).isEqualTo(4);
        assertThat(Severity.BLOCKER.getApiValue()).isEqualTo("BLOCKER");
        assertThat(Severity.CRITICAL.getApiValue()).isEqualTo("CRITICAL");
    }
}
