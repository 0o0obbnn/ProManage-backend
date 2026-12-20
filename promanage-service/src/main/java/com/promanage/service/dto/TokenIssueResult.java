package com.promanage.service.dto;

/**
 * 令牌签发结果
 * <p>
 * 登录成功后由 {@code IAuthService.issueTokens} 返回，封装访问令牌、刷新令牌与过期时间。
 * 将 JWT 基础设施细节隐藏在 Service 层，Controller 仅感知领域结果。
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-03
 */
public record TokenIssueResult(String token, String refreshToken, long expiresInSeconds) {
}
