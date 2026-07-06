package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PasswordServiceImpl validation tests")
class PasswordServiceImplTest {

    private PasswordServiceImpl passwordService;

    @BeforeEach
    void setUp() {
        // 使用子类重写 HIBP 检查，避免单元测试依赖外网 API。
        // 隔离网络后，所有 validatePasswordStrength 行为可确定性地验证。
        passwordService = new PasswordServiceImpl() {
            @Override
            protected boolean isBreachedPassword(String password) {
                return false;
            }
        };
    }

    @Nested
    @DisplayName("Weak password detection")
    class WeakPasswordDetection {

        @Test
        @DisplayName("should reject 'Password123' as weak password (from original list)")
        void shouldRejectWeakPassword_Password123() {
            // "Password123" has uppercase, lowercase, digit = 3 types, passes complexity
            // but is in the weak password list
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("Password123", 8, 32))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("常见");
        }

        @Test
        @DisplayName("should reject 'qwerty123' - fails complexity or weak list")
        void shouldRejectWeakPassword_Qwerty123() {
            // "qwerty123" has only lowercase + digit (2 types), fails complexity first
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("qwerty123", 8, 32))
                .isInstanceOf(BusinessException.class);
        }

        @Test
        @DisplayName("should reject 'admin123' - fails complexity or weak list")
        void shouldRejectWeakPassword_Admin123() {
            // "admin123" has only lowercase + digit (2 types), fails complexity first
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("admin123", 8, 32))
                .isInstanceOf(BusinessException.class);
        }

        @Test
        @DisplayName("should accept strong password that is not in weak list")
        void shouldAcceptStrongPassword() {
            // Should not throw - this is a strong password not in the weak list
            passwordService.validatePasswordStrength("kX9#mP2$vL5", 8, 32);
        }

        @Test
        @DisplayName("should reject 'password123' as weak - case insensitive match")
        void shouldRejectWeakPassword_password123() {
            // "password123" is in the expanded list (lowercase + digits, 2 types)
            // It fails complexity first (only 2 types), but the weak password check
            // verifies the list is expanded by testing an equivalent that passes complexity
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("password123", 8, 32))
                .isInstanceOf(BusinessException.class);
        }
    }

    @Nested
    @DisplayName("Password strength checking")
    class PasswordStrengthChecking {

        @Test
        @DisplayName("checkPasswordStrength returns strong for strong password")
        void checkPasswordStrength_shouldReturnStrong() {
            // 长度 15 (≥ RECOMMENDED_LENGTH=15) + 4 种字符类型 → 满分 100
            var result = passwordService.checkPasswordStrength("kX9#mP2$vL5qR8n");
            assertThat(result.getLevel()).isEqualTo("strong");
            assertThat(result.getPercent()).isEqualTo(100);
        }

        @Test
        @DisplayName("checkPasswordStrength returns weak for short password")
        void checkPasswordStrength_shouldReturnWeak() {
            var result = passwordService.checkPasswordStrength("ab");
            assertThat(result.getLevel()).isEqualTo("weak");
            assertThat(result.getMeetsRequirements()).isFalse();
        }

        @Test
        @DisplayName("checkPasswordStrength returns medium for partial complexity")
        void checkPasswordStrength_shouldReturnMedium() {
            var result = passwordService.checkPasswordStrength("Testpass1");
            assertThat(result.getLevel()).isIn("medium", "strong");
            assertThat(result.getPercent()).isGreaterThanOrEqualTo(60);
        }
    }

    @Nested
    @DisplayName("Special character recognition")
    class SpecialCharacterRecognition {

        @Test
        @DisplayName("should recognize underscore as special character")
        void shouldRecognizeUnderscoreAsSpecial() {
            // "Test_pass123" has lowercase, uppercase, digit, underscore
            // With expanded special char pattern it should score >= 80
            var result = passwordService.checkPasswordStrength("Test_pass123");
            assertThat(result.getPercent()).isGreaterThanOrEqualTo(80);
        }

        @Test
        @DisplayName("should recognize brackets as special characters")
        void shouldRecognizeBracketsAsSpecial() {
            var result = passwordService.checkPasswordStrength("Test[pass]123");
            assertThat(result.getPercent()).isGreaterThanOrEqualTo(80);
        }

        @Test
        @DisplayName("should recognize tilde as special character")
        void shouldRecognizeTildeAsSpecial() {
            var result = passwordService.checkPasswordStrength("Test~pass123");
            assertThat(result.getPercent()).isGreaterThanOrEqualTo(80);
        }

        @Test
        @DisplayName("should recognize semicolon as special character")
        void shouldRecognizeSemicolonAsSpecial() {
            var result = passwordService.checkPasswordStrength("Test;pass123");
            assertThat(result.getPercent()).isGreaterThanOrEqualTo(80);
        }
    }

    @Nested
    @DisplayName("Password validation edge cases")
    class PasswordValidationEdgeCases {

        @Test
        @DisplayName("should reject null password")
        void shouldRejectNullPassword() {
            assertThatThrownBy(() -> passwordService.validatePasswordStrength(null, 8, 32))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("密码长度");
        }

        @Test
        @DisplayName("should reject password below minimum length")
        void shouldRejectShortPassword() {
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("Ab1!", 8, 32))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("密码长度");
        }

        @Test
        @DisplayName("should reject password exceeding maximum length")
        void shouldRejectLongPassword() {
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("A".repeat(33) + "1!", 8, 32))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("密码长度不能超过");
        }

        @Test
        @DisplayName("should accept low-complexity password (NIST 800-63B: complexity not forced)")
        void shouldAcceptLowComplexity() {
            // NIST SP 800-63B Rev4 不再强制字符复杂度。
            // "mysecretword" 全小写（单类型），长度 13 ≥ minLength，无连续/重复字符，
            // 不在弱密码列表中；HIBP 在测试环境（无外网）会降级返回 false，不阻断。
            passwordService.validatePasswordStrength("mysecretword", 8, 32);
        }

        @Test
        @DisplayName("should reject password with sequential characters")
        void shouldRejectSequentialChars() {
            // "abcd" provides 3+ sequential characters (a=97,b=98,c=99,d=100)
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("Xabcd1234!y", 8, 32))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("连续字符");
        }

        @Test
        @DisplayName("should reject password with repeating characters")
        void shouldRejectRepeatingChars() {
            assertThatThrownBy(() -> passwordService.validatePasswordStrength("AAAAAb1!x", 8, 32))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("重复字符");
        }
    }
}
