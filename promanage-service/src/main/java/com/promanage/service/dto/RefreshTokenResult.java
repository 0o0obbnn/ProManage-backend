package com.promanage.service.dto;

/**
 * 令牌刷新结果
 * <p>
 * 由 {@code IAuthService.refreshTokens} 返回，封装刷新后的新访问令牌与过期时间。
 * 刷新令牌本身不变（沿用客户端传入的原令牌）。
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-03
 */
public record RefreshTokenResult(String accessToken, String refreshToken, long expiresInSeconds) {
}
