package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.IAuthService;
import com.promanage.service.IEmailService;
import com.promanage.service.IUserService;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 认证服务实现类
 * <p>
 * 实现用户登录认证、密码验证等功能
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-01
 */
@Slf4j
@Service
public class AuthServiceImpl implements IAuthService {

    private final IUserService userService;
    private final PasswordEncoder passwordEncoder;
    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;
    // B1: 账号锁定相关常量（NIST SP 800-63B + OWASP）
    private static final String LOGIN_FAIL_PREFIX = "auth:login:fail:";
    private static final String LOGIN_LOCK_PREFIX = "auth:login:lock:";
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final int LOCK_DURATION_MINUTES = 30;
    private final IEmailService emailService;
    private final JwtTokenProvider jwtTokenProvider;
    private static final String RESET_CODE_PREFIX = "password_reset:";
    private static final String REGISTER_LOCK_PREFIX = "register_lock:";
    private static final int CODE_EXPIRATION_MINUTES = 5;
    private static final int REGISTER_LOCK_TIMEOUT_SECONDS = 10;
    // H1: 验证码防爆破 —— 同一邮箱校验失败计数与发送频率限制
    private static final String RESET_CODE_FAIL_PREFIX = "password_reset_fail:";
    private static final String RESET_CODE_SEND_PREFIX = "password_reset_send:";
    private static final int MAX_RESET_CODE_VERIFY_FAILURES = 5;
    private static final int RESET_CODE_SEND_INTERVAL_SECONDS = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TokenBlacklistService tokenBlacklistService;

    private boolean isRedisAvailable() {
        return redisTemplate != null;
    }

    public AuthServiceImpl(final IUserService userService,
                           final PasswordEncoder passwordEncoder,
                           final IEmailService emailService,
                           final JwtTokenProvider jwtTokenProvider,
                           final TokenBlacklistService tokenBlacklistService) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenBlacklistService = tokenBlacklistService;
    }


    @Override
    public User authenticate(final String email, final String password) {
        // B1: 检查账号是否被锁定（NIST SP 800-63B 账号级锁定）
        if (isRedisAvailable()) {
            final String lockKey = LOGIN_LOCK_PREFIX + email;
            boolean locked = false;
            try {
                locked = Boolean.TRUE.equals(redisTemplate.hasKey(lockKey));
            } catch (Exception e) {
                // 仅 Redis 异常降级放行；锁定 BusinessException 必须在 try 外抛出，不能被兜底 catch 吞掉
                log.warn("Redis 锁定检查异常，降级放行: {}", e.getMessage());
            }
            if (locked) {
                log.warn("账号已锁定, email={}", email);
                throw new BusinessException(ResultCode.UNAUTHORIZED, "邮箱或密码错误");
            }
        }

        log.info("用户认证, email={}", email);

        // 按邮箱查询用户
        final User user = userService.getByEmail(email);
        if (user == null || user.getDeleted()) {
            log.warn("用户不存在, email={}", email);
            recordLoginFailure(email);
            throw new BusinessException(ResultCode.UNAUTHORIZED, "邮箱或密码错误");
        }

        // 验证密码
        if (!passwordEncoder.matches(password, user.getPassword())) {
            log.warn("密码错误, email={}", email);
            recordLoginFailure(email);
            throw new BusinessException(ResultCode.UNAUTHORIZED, "邮箱或密码错误");
        }

        // 检查用户状态 (1=启用, 0=禁用, 2=锁定)
        if (user.getStatus() == null || user.getStatus() != 1) {
            log.warn("用户状态异常, email={}, status={}", email, user.getStatus());
            String message = "账户已被禁用";
            if (user.getStatus() != null && user.getStatus() == 2) {
                message = "账户已被锁定";
            }
            throw new BusinessException(ResultCode.FORBIDDEN, message);
        }

        // B1: 认证成功，重置失败计数器（NIST 800-63B: 成功后清除失败记录）
        if (isRedisAvailable()) {
            try {
                redisTemplate.delete(LOGIN_FAIL_PREFIX + email);
            } catch (Exception e) {
                log.warn("Redis重置失败计数异常: {}", e.getMessage());
            }
        }

        log.info("用户认证成功, email={}, userId={}", email, user.getId());
        return user;
    }

    /**
     * B1: 记录登录失败次数，达到阈值时锁定账号。
     */
    private void recordLoginFailure(final String email) {
        if (!isRedisAvailable()) {
            return;
        }
        try {
            final String failKey = LOGIN_FAIL_PREFIX + email;
            final Long failCount = redisTemplate.opsForValue().increment(failKey);
            if (failCount != null) {
                // H1 修复: 仅首次失败设 TTL（固定窗口），避免滑动窗口 DoS
                if (failCount == 1L) {
                    redisTemplate.expire(failKey, LOCK_DURATION_MINUTES, TimeUnit.MINUTES);
                }
                if (failCount >= MAX_LOGIN_ATTEMPTS) {
                    final String lockKey = LOGIN_LOCK_PREFIX + email;
                    redisTemplate.opsForValue().set(lockKey, java.util.UUID.randomUUID().toString(),
                            LOCK_DURATION_MINUTES, TimeUnit.MINUTES);
                    log.warn("账号已锁定 {} 分钟, email={}", LOCK_DURATION_MINUTES, email);
                }
            }
        } catch (Exception e) {
            log.warn("Redis记录登录失败异常, 降级跳过: {}", e.getMessage());
        }
    }

    @Override
    public void updateLastLogin(final Long userId, final String ipAddress) {
        log.info("更新最后登录信息, userId={}, ipAddress={}", userId, ipAddress);
        userService.updateLastLogin(userId, ipAddress);
    }

    /**
     * 用户注册
     * <p>
     * 使用Redis分布式锁防止并发注册导致的重复用户创建
     * </p>
     *
     * @param username 用户名
     * @param password 密码
     * @param email 邮箱
     * @param phone 电话
     * @param realName 真实姓名
     * @return 注册成功的用户
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public User register(final String username, final String password, final String email, final String phone, final String realName) {
        // 邮箱登录模式：用户名为可选的内部句柄，缺省时按邮箱自动生成唯一值
        final String resolvedUsername = (username == null || username.isBlank()) ? generateUniqueUsername(email) : username;
        log.info("用户注册, username={}, email={}", resolvedUsername, email);

        // 使用Redis分布式锁防止并发注册
        final String usernameLockKey = REGISTER_LOCK_PREFIX + "username:" + resolvedUsername;
        final String emailLockKey = REGISTER_LOCK_PREFIX + "email:" + email;
        final String usernameToken = java.util.UUID.randomUUID().toString();  // SP-4 S13 锁值 UUID
        final String emailToken = java.util.UUID.randomUUID().toString();

        // 尝试获取用户名锁
        final Boolean usernameLockAcquired;
        if (isRedisAvailable()) {
            usernameLockAcquired = redisTemplate.opsForValue()
                    .setIfAbsent(usernameLockKey, usernameToken, REGISTER_LOCK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } else {
            usernameLockAcquired = true;
        }

        if (Boolean.FALSE.equals(usernameLockAcquired)) {
            log.warn("用户名注册冲突，其他请求正在注册相同用户名, username={}", resolvedUsername);
            throw new BusinessException(ResultCode.BAD_REQUEST, "系统繁忙，请稍后重试");
        }

        try {
            // 尝试获取邮箱锁
            final Boolean emailLockAcquired;
            if (isRedisAvailable()) {
                emailLockAcquired = redisTemplate.opsForValue()
                        .setIfAbsent(emailLockKey, emailToken, REGISTER_LOCK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } else {
                emailLockAcquired = true;
            }

            if (Boolean.FALSE.equals(emailLockAcquired)) {
                log.warn("邮箱注册冲突，其他请求正在注册相同邮箱, email={}", email);
                throw new BusinessException(ResultCode.BAD_REQUEST, "系统繁忙，请稍后重试");
            }

            try {
                // 双重检查：验证用户名唯一性
                if (userService.existsByUsername(resolvedUsername)) {
                    log.warn("用户名已存在, username={}", resolvedUsername);
                    throw new BusinessException(ResultCode.BAD_REQUEST, "用户名已存在");
                }

                // 双重检查：验证邮箱唯一性
                if (userService.existsByEmail(email)) {
                    log.warn("邮箱已被注册, email={}", email);
                    throw new BusinessException(ResultCode.BAD_REQUEST, "邮箱已被注册");
                }

                // 创建用户实体
                final User user = new User();
                user.setUsername(resolvedUsername);
                user.setPassword(password);  // 密码会在 register 方法中自动加密
                user.setEmail(email);
                user.setPhone(phone);
                user.setRealName(realName);
                user.setStatus(1);  // 1-启用
                user.setDeleted(false);

                // 调用 userService.register 创建用户并分配默认角色
                // 捕获数据库层面的唯一约束违反异常（最后一道防线）
                Long userId;
                try {
                    userId = userService.register(user);
                    log.info("用户注册成功, username={}, userId={}", resolvedUsername, userId);
                } catch (DuplicateKeyException e) {
                    log.error("数据库唯一约束冲突，用户名或邮箱已存在, username={}, email={}", resolvedUsername, email, e);
                    // 判断是用户名还是邮箱冲突
                    if (e.getMessage() != null && e.getMessage().contains("username")) {
                        throw new BusinessException(ResultCode.BAD_REQUEST, "用户名已存在", e);
                    } else {
                        throw new BusinessException(ResultCode.BAD_REQUEST, "邮箱已被注册", e);
                    }
                }

                // 发送欢迎邮件（异步，不影响注册流程）
                try {
                    emailService.sendWelcomeEmail(email, resolvedUsername);
                    log.info("欢迎邮件已发送, email={}", email);
                } catch (Exception e) {
                    log.warn("欢迎邮件发送跳过, email={}, error={}", email, e.getMessage());
                    log.debug("欢迎邮件发送异常堆栈", e);
                    // 邮件发送失败不影响注册
                }

                // 返回创建的用户
                return userService.getByUsername(resolvedUsername);

            } finally {
                // 释放邮箱锁
                releaseLock(emailLockKey, emailToken);  // SP-4 S13 CAS 原子释放
            }
        } finally {
            // 释放用户名锁
            releaseLock(usernameLockKey, usernameToken);
        }
    }

    /** SP-4 S13: Redis 锁 CAS 原子释放(仅持有者 token 匹配才删,防他人释放) */
    private void releaseLock(final String key, final String token) {
        if (isRedisAvailable()) {
            final org.springframework.data.redis.core.script.DefaultRedisScript<Long> script =
                new org.springframework.data.redis.core.script.DefaultRedisScript<>(
                    "if redis.call('get',KEYS[1])==ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end",
                    Long.class);
            redisTemplate.execute(script, java.util.List.of(key), token);
        }
    }

    /**
     * 邮箱登录模式下，为新用户生成唯一的内部用户名句柄。
     * <p>
     * 以邮箱本地部分为基底（仅保留字母、数字、下划线），追加随机短后缀，
     * 并校验唯一性，确保符合用户名格式约束 {@code ^[a-zA-Z0-9_]+$}。
     * </p>
     *
     * @param email 用户邮箱
     * @return 唯一用户名
     */
    private String generateUniqueUsername(final String email) {
        String base = "user";
        if (email != null && email.contains("@")) {
            final String local = email.substring(0, email.indexOf('@'))
                    .toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z0-9_]", "");
            if (!local.isBlank()) {
                base = local.length() > 16 ? local.substring(0, 16) : local;
            }
        }
        for (int i = 0; i < 8; i++) {
            final String candidate = base + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
            if (!userService.existsByUsername(candidate)) {
                return candidate;
            }
        }
        // 极小概率持续冲突时，回退到完整 UUID 后缀
        return base + "_" + UUID.randomUUID().toString().replace("-", "");
    }

    @Override
    public void sendPasswordResetCode(final String email) {
        log.info("发送密码重置验证码, email={}", email);

        // 验证邮箱是否存在
        // #5 修复: 账号枚举防护 —— 未注册邮箱不再回显差异化的 NOT_FOUND，静默返回即可，
        // Controller 对外统一返回"验证码已发送到您的邮箱"，注册状态差异只留在日志
        final User user = userService.getByEmail(email);
        if (user == null || user.getDeleted()) {
            log.warn("邮箱未注册，静默忽略发送请求, email={}", email);
            return;
        }

        // #6 修复: Redis 不可用时验证码无任何存储（本类不存在内存存储），若照常发邮件，
        // 用户会收到验证码却永远无法通过校验（静默黑洞）——改为 fail-fast 拒绝发送
        if (!isRedisAvailable()) {
            log.error("Redis 不可用，密码重置验证码无法存储，拒绝发送, email={}", email);
            throw new BusinessException(ResultCode.SERVICE_UNAVAILABLE, "服务暂时不可用，请稍后重试");
        }

        // H1: 同一邮箱发送频率限制 —— 60 秒内只允许发送一次，防止验证码重复请求与邮件轰炸
        final Boolean acquired = redisTemplate.opsForValue().setIfAbsent(
                RESET_CODE_SEND_PREFIX + email, "1", RESET_CODE_SEND_INTERVAL_SECONDS, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(acquired)) {
            log.warn("验证码发送过于频繁, email={}", email);
            throw new BusinessException(ResultCode.TOO_MANY_REQUESTS, "发送过于频繁，请稍后再试");
        }

        // 生成6位数字验证码
        final String code = String.format("%06d", RANDOM.nextInt(1_000_000));

        // 存入Redis，有效期5分钟
        final String key = RESET_CODE_PREFIX + email;
        redisTemplate.opsForValue().set(key, code, CODE_EXPIRATION_MINUTES, TimeUnit.MINUTES);
        // 新验证码生效，重置同一邮箱上一轮的失败计数（重新开始防爆破窗口）
        redisTemplate.delete(RESET_CODE_FAIL_PREFIX + email);

        // 发送邮件
        try {
            emailService.sendPasswordResetCode(email, code);
            log.info("密码重置验证码已发送, email={}", email);
        } catch (Exception e) {
            log.error("发送验证码邮件失败, email={}", email, e);
            // 即使邮件发送失败，也不删除验证码，以便开发环境测试
            // 在生产环境中可以考虑抛出异常
            throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, "邮件发送失败，请稍后重试", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean verifyResetCode(final String email, final String code) {
        log.info("验证密码重置验证码, email={}", email);

        final String key = RESET_CODE_PREFIX + email;
        final String storedCode = isRedisAvailable() ? redisTemplate.opsForValue().get(key) : null;

        if (storedCode == null) {
            log.warn("验证码不存在或已过期, email={}", email);
            return false;
        }

        final boolean valid = storedCode.equals(code);
        if (!valid) {
            // H1: 防爆破 —— 校验失败计数，达到上限直接作废当前验证码
            recordResetCodeFailure(email, key);
        }
        log.info("验证码验证结果, email={}, valid={}", email, valid);
        return valid;
    }

    /**
     * H1: 记录同一邮箱的验证码校验失败次数，累计 5 次后作废当前验证码，
     * 防止对 6 位数字验证码进行暴力枚举（配合 RateLimitFilter 的 IP 级限流形成双层防护）。
     * <p>
     * 计数器与验证码同生命周期（首次失败时设置 5 分钟 TTL），
     * 且 sendPasswordResetCode 下发新验证码时会删除计数器，保证每轮验证码独立计数。
     * </p>
     *
     * @param email   用户邮箱
     * @param codeKey 当前验证码的 Redis key
     */
    private void recordResetCodeFailure(final String email, final String codeKey) {
        if (!isRedisAvailable()) {
            return;
        }
        try {
            final String failKey = RESET_CODE_FAIL_PREFIX + email;
            final Long failures = redisTemplate.opsForValue().increment(failKey);
            if (failures != null && failures == 1L) {
                redisTemplate.expire(failKey, CODE_EXPIRATION_MINUTES, TimeUnit.MINUTES);
            }
            if (failures != null && failures >= MAX_RESET_CODE_VERIFY_FAILURES) {
                redisTemplate.delete(codeKey);
                log.warn("验证码校验失败次数达到上限，已作废验证码, email={}, failures={}", email, failures);
            }
        } catch (Exception e) {
            // 计数失败不阻断校验主流程（Redis 降级场景），IP 级限流仍然生效
            log.warn("Redis 记录验证码失败计数异常: {}", e.getMessage());
        }
    }

    @Override
    public void resetPassword(final String email, final String code, final String newPassword) {
        log.info("重置密码, email={}", email);

        // 验证验证码
        if (!verifyResetCode(email, code)) {
            log.warn("验证码无效, email={}", email);
            throw new BusinessException(ResultCode.BAD_REQUEST, "验证码无效或已过期");
        }

        // 获取用户
        final User user = userService.getByEmail(email);
        if (user == null || user.getDeleted()) {
            log.warn("用户不存在, email={}", email);
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }

        // 重置密码 (使用验证码重置方法，不需要当前用户登录)
        userService.resetPasswordByVerification(user.getId(), newPassword);

        // 删除验证码
        final String key = RESET_CODE_PREFIX + email;
        if (isRedisAvailable()) {
            redisTemplate.delete(key);
        }

        log.info("密码重置成功, email={}, userId={}", email, user.getId());
    }

    @Override
    public String generateAccessToken(final String username, final Long userId, final String authorities, final Long organizationId) {
        return jwtTokenProvider.generateToken(username, userId, authorities, organizationId);
    }

    @Override
    public String generateRefreshToken(final String username) {
        return jwtTokenProvider.generateRefreshToken(username);
    }

    @Override
    public long getAccessTokenExpirationSeconds() {
        return jwtTokenProvider.getJwtExpirationMs() / 1000;
    }

    @Override
    public void invalidatePreviousSession(final Long userId, final String newToken) {
        tokenBlacklistService.invalidatePreviousSession(userId, newToken);
    }

    @Override
    public void blacklistToken(final String token) {
        tokenBlacklistService.blacklistToken(token);
    }

    @Override
    public boolean isTokenBlacklisted(final String token) {
        return tokenBlacklistService.isBlacklisted(token);
    }

    @Override
    public boolean isTokenValid(final String token) {
        return jwtTokenProvider.validateToken(token);
    }

    @Override
    public String extractUsername(final String token) {
        return jwtTokenProvider.getUsernameFromToken(token);
    }

    @Override
    public Long extractUserId(final String token) {
        return jwtTokenProvider.getUserIdFromToken(token);
    }
}
