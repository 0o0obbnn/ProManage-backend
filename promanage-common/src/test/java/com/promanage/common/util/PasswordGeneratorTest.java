package com.promanage.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PasswordGenerator 随机强密码生成 (SP-4 S10)")
class PasswordGeneratorTest {

    @Test
    @DisplayName("generate 返回指定长度,小于8按8")
    void generate_shouldReturnExpectedLength() {
        assertThat(PasswordGenerator.generate(12)).hasSize(12);
        assertThat(PasswordGenerator.generate(5)).hasSize(8);
    }

    @Test
    @DisplayName("generate 含大小写字母、数字、特殊字符各至少1个")
    void generate_shouldContainAllCharClasses() {
        String pwd = PasswordGenerator.generate(16);
        assertThat(pwd).matches(".*[A-Z].*");
        assertThat(pwd).matches(".*[a-z].*");
        assertThat(pwd).matches(".*[0-9].*");
        assertThat(pwd).matches(".*[!@#$%^&*].*");
    }

    @Test
    @DisplayName("generate 两次结果不同(随机性)")
    void generate_shouldBeRandom() {
        String a = PasswordGenerator.generate(20);
        String b = PasswordGenerator.generate(20);
        assertThat(a).isNotEqualTo(b);
    }
}
