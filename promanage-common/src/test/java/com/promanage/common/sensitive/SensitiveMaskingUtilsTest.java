package com.promanage.common.sensitive;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SensitiveMaskingUtils} 手机号脱敏单测（PR-4 Q2）。
 * <p>
 * 重点验证 {@code maskPhone} 的 {@code <= 7} 边界修复：7 位输入不应泄露全部明文。
 * </p>
 */
class SensitiveMaskingUtilsTest {

    /**
     * 断言脱敏输出存在、且不包含完整明文输入。
     */
    private static void assertMasked(String raw, String masked, String label) {
        assertNotNull(masked, label + ": 脱敏结果不应为 null");
        assertFalse(masked.contains(raw),
                label + ": 脱敏结果不应包含完整明文输入 (raw=" + raw + ", masked=" + masked + ")");
        assertTrue(masked.contains("*"), label + ": 脱敏结果应至少包含一个掩码字符 *");
    }

    @Nested
    @DisplayName("maskPhone 各长度边界")
    class MaskPhoneBoundaryTest {

        @Test
        @DisplayName("4 位输入（短输入路径）应被脱敏")
        void maskPhone_4Chars_shouldBeMasked() {
            String raw = "1234";
            String masked = SensitiveMaskingUtils.mask(raw, SensitiveType.PHONE);
            // length 4 <= 7 → maskMiddle(1,1) → "1**4"
            assertMasked(raw, masked, "4-char");
            assertEquals(4, masked.length(), "4-char: 长度应保持不变");
            assertEquals('1', masked.charAt(0), "4-char: 首位应保留");
            assertEquals('4', masked.charAt(3), "4-char: 末位应保留");
        }

        @Test
        @DisplayName("7 位输入必须不泄露全部数字（<=7 边界修复回归）")
        void maskPhone_7Chars_mustNotLeakAllDigits() {
            String raw = "1234567";
            String masked = SensitiveMaskingUtils.mask(raw, SensitiveType.PHONE);
            // 关键回归：原实现 `length < 7` 使 7 位走 else 分支（保留前3+后4=7位全部明文）。
            // 修复后 `<= 7` 走 maskMiddle(1,1) → "1*****7"。
            assertMasked(raw, masked, "7-char");
            assertEquals("1*****7", masked,
                    "7-char: 应走 maskMiddle 路径，仅保留首尾各 1 位");
            assertFalse(masked.contains("23456"),
                    "7-char: 中间 5 位不应出现在结果中");
        }

        @Test
        @DisplayName("8 位输入应被部分脱敏")
        void maskPhone_8Chars_shouldBePartiallyMasked() {
            String raw = "12345678";
            String masked = SensitiveMaskingUtils.mask(raw, SensitiveType.PHONE);
            // length 8 > 7 → 前3 + "****" + 后4 → "123****5678"
            assertMasked(raw, masked, "8-char");
            assertEquals("123****5678", masked, "8-char: 前3后4格式");
        }

        @Test
        @DisplayName("10 位输入应被部分脱敏")
        void maskPhone_10Chars_shouldBePartiallyMasked() {
            String raw = "1234567890";
            String masked = SensitiveMaskingUtils.mask(raw, SensitiveType.PHONE);
            // 前3 + "****" + 后4 → "123****7890"
            assertMasked(raw, masked, "10-char");
            assertEquals("123****7890", masked, "10-char: 前3后4格式");
        }

        @Test
        @DisplayName("11 位标准中国大陆手机号应为 138****8000 格式")
        void maskPhone_11Chars_standardCnMobileFormat() {
            String raw = "13812348000";
            String masked = SensitiveMaskingUtils.mask(raw, SensitiveType.PHONE);
            assertMasked(raw, masked, "11-char");
            assertEquals("138****8000", masked, "11-char: 应为 XXX****XXXX 格式");
            // 显式校验 XXX****XXXX 结构：3 位 + 4 个星 + 4 位
            assertTrue(masked.matches("\\d{3}\\*{4}\\d{4}"),
                    "11-char: 应匹配 ^\\d{3}\\*{4}\\d{4}$");
        }

        @Test
        @DisplayName("13 位输入应被部分脱敏")
        void maskPhone_13Chars_shouldBePartiallyMasked() {
            String raw = "1234567890123";
            String masked = SensitiveMaskingUtils.mask(raw, SensitiveType.PHONE);
            // 前3 + "****" + 后4 → "123****0123"
            assertMasked(raw, masked, "13-char");
            assertEquals("123****0123", masked, "13-char: 前3后4格式");
        }
    }

    @Nested
    @DisplayName("边界输入（null / 空串 / 空白）")
    class EdgeCaseTest {

        @Test
        @DisplayName("null 输入应原样返回 null")
        void maskPhone_nullShouldReturnNull() {
            assertEquals(null, SensitiveMaskingUtils.mask(null, SensitiveType.PHONE));
        }

        @Test
        @DisplayName("空字符串应原样返回")
        void maskPhone_emptyShouldReturnEmpty() {
            assertEquals("", SensitiveMaskingUtils.mask("", SensitiveType.PHONE));
        }
    }
}
