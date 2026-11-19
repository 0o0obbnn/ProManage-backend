package com.promanage.common.sensitive;

import org.apache.commons.lang3.StringUtils;

/**
 * 敏感信息脱敏工具
 */
public final class SensitiveMaskingUtils {

    private SensitiveMaskingUtils() {
    }

    public static String mask(final String raw, final SensitiveType type) {
        if (raw == null) {
            return null;
        }
        if (StringUtils.isBlank(raw)) {
            return raw;
        }
        return switch (type) {
            case PHONE -> maskPhone(raw);
            case EMAIL -> maskEmail(raw);
            case ID_CARD -> maskIdCard(raw);
            case NAME -> maskName(raw);
            case IP_ADDRESS -> maskIp(raw);
        };
    }

    private static String maskPhone(final String phone) {
        // 边界修复：原 `< 7` 对 7 位输入走 else 分支，保留前 3 + 后 4 = 全部 7 位，脱敏完全失效。
        // 改为 `<= 7`，让 7 位及以下走 maskMiddle（仅保留首尾各 1 位）。
        if (phone.length() <= 7) {
            return maskMiddle(phone, 1, 1);
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private static String maskEmail(final String email) {
        final int at = email.indexOf('@');
        if (at <= 1) {
            return "***";
        }
        final String local = email.substring(0, at);
        final String domain = email.substring(at + 1);
        final String maskedLocal = local.charAt(0) + "***";
        if (StringUtils.isBlank(domain)) {
            return maskedLocal + "@***";
        }
        final String[] parts = domain.split("\\.", 2);
        final String maskedDomain = parts[0].charAt(0) + "***";
        return parts.length == 2 ? maskedLocal + "@" + maskedDomain + "." + parts[1] : maskedLocal + "@" + maskedDomain;
    }

    private static String maskIdCard(final String idCard) {
        if (idCard.length() <= 8) {
            return maskMiddle(idCard, 2, 2);
        }
        return idCard.substring(0, 4) + "**********" + idCard.substring(idCard.length() - 4);
    }

    private static String maskName(final String name) {
        if (name.length() <= 1) {
            return "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 1);
    }

    private static String maskIp(final String ip) {
        final String[] segments = ip.split("\\.");
        if (segments.length == 4) {
            return segments[0] + "." + segments[1] + ".*.*";
        }
        return "***";
    }

    private static String maskMiddle(final String value, final int keepStart, final int keepEnd) {
        if (value.length() <= keepStart + keepEnd) {
            return "*".repeat(value.length());
        }
        return value.substring(0, keepStart) + "*".repeat(value.length() - keepStart - keepEnd) + value.substring(value.length() - keepEnd);
    }
}
