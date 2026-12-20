package com.promanage.service;

import com.promanage.common.entity.User;

/**
 * 认证服务接口
 * <p>
 * 提供用户登录、登出、令牌刷新等认证相关功能
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-01
 */
public interface IAuthService {

    /**
     * 用户认证
     * <p>
     * 验证邮箱和密码，返回认证成功的用户信息
     * </p>
     *
     * @param email 登录邮箱
     * @param password 密码
     * @return 用户信息
     */
    User authenticate(String email, String password);

    /**
     * 更新最后登录信息
     * <p>
     * 记录用户最后登录时间和IP地址
     * </p>
     *
     * @param userId 用户ID
     * @param ipAddress IP地址
     */
    void updateLastLogin(Long userId, String ipAddress);

    /**
     * 用户注册
     * <p>
     * 创建新用户账号并分配默认角色
     * </p>
     *
     * @param username 用户名
     * @param password 密码（明文）
     * @param email 电子邮箱
     * @param phone 手机号码（可选）
     * @param realName 真实姓名（可选）
     * @return 新创建的用户信息
     */
    User register(String username, String password, String email, String phone, String realName);

    /**
     * 发送密码重置验证码
     * <p>
     * 向用户邮箱发送6位数字验证码，用于重置密码
     * </p>
     *
     * @param email 电子邮箱
     */
    void sendPasswordResetCode(String email);

    /**
     * 验证密码重置验证码
     * <p>
     * 验证用户输入的验证码是否正确且未过期
     * </p>
     *
     * @param email 电子邮箱
     * @param code 验证码
     * @return 是否验证成功
     */
    boolean verifyResetCode(String email, String code);

    /**
     * 重置密码
     * <p>
     * 通过验证码重置用户密码
     * </p>
     *
     * @param email 电子邮箱
     * @param code 验证码
     * @param newPassword 新密码
     */
    void resetPassword(String email, String code, String newPassword);

    /**
     * 生成访问令牌（委托 JwtTokenProvider.generateToken）
     *
     * @param username 用户名
     * @param userId 用户 ID
     * @param authorities 权限列表（逗号分隔）
     * @param organizationId 组织 ID
     * @return JWT 访问令牌
     */
    String generateAccessToken(String username, Long userId, String authorities, Long organizationId);

    /**
     * 生成刷新令牌（委托 JwtTokenProvider.generateRefreshToken）
     *
     * @param username 用户名
     * @return JWT 刷新令牌
     */
    String generateRefreshToken(String username);

    /**
     * 访问令牌有效期（秒）= JwtTokenProvider.getJwtExpirationMs() / 1000
     *
     * @return 有效期秒数
     */
    long getAccessTokenExpirationSeconds();

    /**
     * 作废用户之前会话令牌（B2 多端挤退，委托 TokenBlacklistService.invalidatePreviousSession）
     *
     * @param userId 用户 ID
     * @param newToken 新令牌
     */
    void invalidatePreviousSession(Long userId, String newToken);

    /**
     * 令牌加黑名单（登出，委托 TokenBlacklistService.blacklistToken）
     *
     * @param token 令牌
     */
    void blacklistToken(String token);

    /**
     * 令牌是否已加黑名单（委托 TokenBlacklistService.isBlacklisted）
     *
     * @param token 令牌
     * @return true 若已黑名单
     */
    boolean isTokenBlacklisted(String token);

    /**
     * 令牌是否有效（签名+过期，委托 JwtTokenProvider.validateToken）
     *
     * @param token 令牌
     * @return true 若有效
     */
    boolean isTokenValid(String token);

    /**
     * 从令牌提取用户名（委托 JwtTokenProvider.getUsernameFromToken）
     *
     * @param token 令牌
     * @return 用户名
     */
    String extractUsername(String token);

    /**
     * 从令牌提取用户 ID（WS 握手用，委托 JwtTokenProvider.getUserIdFromToken）
     *
     * @param token 令牌
     * @return 用户 ID
     */
    Long extractUserId(String token);
}
