package com.promanage.common.enums;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * UserStatus 枚举测试（M2-07a）。
 * <p>
 * 覆盖 API String 序列化 + DB code 映射（0-禁用, 1-启用, 2-锁定）。
 * UserStatus 历史代码值（1/2/3）与 DB schema（0/1/2）不一致，已对齐。
 */
@DisplayName("UserStatus 枚举 (API String 序列化)")
class UserStatusTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("@JsonValue 序列化为 UPPER_SNAKE 字符串")
    void shouldSerializeAsString() throws Exception {
        assertThat(objectMapper.writeValueAsString(UserStatus.DISABLED)).isEqualTo("\"DISABLED\"");
        assertThat(objectMapper.writeValueAsString(UserStatus.ACTIVE)).isEqualTo("\"ACTIVE\"");
        assertThat(objectMapper.writeValueAsString(UserStatus.LOCKED)).isEqualTo("\"LOCKED\"");
    }

    @Test
    @DisplayName("@JsonCreator 反序列化字符串为枚举（大小写不敏感）")
    void shouldDeserializeFromString() throws Exception {
        assertThat(objectMapper.readValue("\"ACTIVE\"", UserStatus.class)).isEqualTo(UserStatus.ACTIVE);
        assertThat(objectMapper.readValue("\"locked\"", UserStatus.class)).isEqualTo(UserStatus.LOCKED);
        assertThat(objectMapper.readValue("\"DISABLED\"", UserStatus.class)).isEqualTo(UserStatus.DISABLED);
    }

    @Test
    @DisplayName("getByCode 映射对齐 DB schema：0→DISABLED, 1→ACTIVE, 2→LOCKED, null→null")
    void shouldMapCodeToEnum() {
        assertThat(UserStatus.getByCode(0)).isEqualTo(UserStatus.DISABLED);
        assertThat(UserStatus.getByCode(1)).isEqualTo(UserStatus.ACTIVE);
        assertThat(UserStatus.getByCode(2)).isEqualTo(UserStatus.LOCKED);
        assertThat(UserStatus.getByCode(null)).isNull();
        assertThat(UserStatus.getByCode(99)).isNull();
    }
}
