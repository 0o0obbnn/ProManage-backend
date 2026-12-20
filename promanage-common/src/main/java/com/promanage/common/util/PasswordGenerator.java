package com.promanage.common.util;

import java.security.SecureRandom;

/**
 * 随机强密码生成器（SP-4 S10：替代硬编码临时密码）。
 * <p>
 * 保证含大写、小写、数字、特殊字符各至少 1 个，避免视觉易混字符（I/O/0/1/l）。
 * 纯工具、无依赖、线程安全（{@link SecureRandom}）。
 * </p>
 */
public final class PasswordGenerator {

    /** 去除视觉易混字符（I O 0 1 l）的字符集 */
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGIT = "23456789";
    private static final String SPECIAL = "!@#$%^&*";
    private static final String ALL = UPPER + LOWER + DIGIT + SPECIAL;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordGenerator() {
    }

    /**
     * 生成长度为 {@code length} 的随机密码，各类字符各至少 1 个。
     *
     * @param length 期望长度（&lt;8 时按 8 处理）
     * @return 随机密码
     */
    public static String generate(final int length) {
        final int len = Math.max(length, 8);
        final StringBuilder sb = new StringBuilder(len);
        // 各类至少 1 个，保证复杂度
        sb.append(UPPER.charAt(RANDOM.nextInt(UPPER.length())))
          .append(LOWER.charAt(RANDOM.nextInt(LOWER.length())))
          .append(DIGIT.charAt(RANDOM.nextInt(DIGIT.length())))
          .append(SPECIAL.charAt(RANDOM.nextInt(SPECIAL.length())));
        for (int i = 4; i < len; i++) {
            sb.append(ALL.charAt(RANDOM.nextInt(ALL.length())));
        }
        // Fisher–Yates 打乱，避免前 4 位固定类别
        final char[] chars = sb.toString().toCharArray();
        for (int i = chars.length - 1; i > 0; i--) {
            final int j = RANDOM.nextInt(i + 1);
            final char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return String.valueOf(chars);
    }
}
