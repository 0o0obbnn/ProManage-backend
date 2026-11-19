package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.config.UserProperties;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.util.PasswordGenerator;
import com.promanage.service.entity.Permission;
import com.promanage.service.entity.Role;
import com.promanage.common.entity.User;
import com.promanage.service.entity.UserRole;
import com.promanage.service.mapper.PermissionMapper;
import com.promanage.service.mapper.RoleMapper;
import com.promanage.service.mapper.UserMapper;
import com.promanage.service.mapper.UserRoleMapper;
import com.promanage.service.ILicenseService;
import com.promanage.service.IPasswordService;
import com.promanage.service.IUserService;
import com.promanage.service.IPermissionService;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.infrastructure.security.TokenBlacklistService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.promanage.infrastructure.security.CustomUserDetails;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements IUserService, UserDetailsService {

    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMapper roleMapper;
    private final PermissionMapper permissionMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserProperties userProperties;
    private final CacheManager cacheManager;
    private final IPasswordService passwordService;
    private final IPermissionService permissionService;
    private final ILicenseService licenseService;
    private final TokenBlacklistService tokenBlacklistService;

    @Override
    public UserDetails loadUserByUsername(final String username) {
        log.debug("Authenticating user with username: {}", username);
        final User user = this.getByUsername(username);
        if (user == null) {
            log.warn("User not found with username: {}", username);
            throw new UsernameNotFoundException("User not found with username: " + username);
        }

        // Load user's roles and permissions from the database
        final List<GrantedAuthority> authorities = loadUserAuthorities(user.getId());

        return CustomUserDetails.create(user, authorities);
    }

    private List<GrantedAuthority> loadUserAuthorities(final Long userId) {
        final List<GrantedAuthority> authorities = new ArrayList<>();

        final List<Role> roles = getUserRoles(userId);
        if (roles.isEmpty()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
            return authorities;
        }

        for (final Role role : roles) {
            final String roleCode = role.getRoleCode();
            if (roleCode != null && !roleCode.isBlank()) {
                final String authority = roleCode.startsWith("ROLE_") ? roleCode : "ROLE_" + roleCode;
                authorities.add(new SimpleGrantedAuthority(authority));
            }
        }

        final List<Permission> permissions = getUserPermissions(userId);
        for (final Permission permission : permissions) {
            final String permCode = permission.getPermissionCode();
            if (permCode != null && !permCode.isBlank()) {
                authorities.add(new SimpleGrantedAuthority(permCode));
            }
        }

        return authorities;
    }

    @Override
    // SP-2(NEW-2) 核实: User 为单组织模型(organization_id 单值),#id/#username/#email 均全局唯一,
    // 本类 @Cacheable 的 key 不跨租户污染,无需加 organizationId。
    @Cacheable(value = "users:id", key = "#id", unless = "#result == null")
    public User getById(final Long id) {
        log.info("查询用户详情, id={}", id);

        if (id == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "用户ID不能为空");
        }

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        if (!currentUserId.equals(id) && !permissionService.isSuperAdmin(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能查看自己的详细信息");
        }

        final User user = userMapper.selectById(id);
        if (user == null || user.getDeleted()) {
            log.warn("用户不存在, id={}", id);
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        return user;
    }

    @Override
    public User findById(final Long id) {
        if (id == null) {
            return null;
        }
        return userMapper.selectById(id);
    }

    @Override
    public Map<Long, User> getByIds(final List<Long> ids) {
        log.info("批量查询用户, ids={}", ids);

        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }

        final List<Long> uniqueIds = ids.stream()
            .distinct()
            .filter(id -> id != null)
            .collect(Collectors.toList());

        if (uniqueIds.isEmpty()) {
            return Collections.emptyMap();
        }

        final List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>().in(User::getId, uniqueIds));

        final Map<Long, User> userMap = users.stream()
            .filter(user -> user != null && !user.getDeleted())
            .collect(Collectors.toMap(User::getId, user -> user));

        log.info("批量查询用户完成, 请求数量={}, 查询到数量={}", uniqueIds.size(), userMap.size());
        return userMap;
    }

    @Override
    @Cacheable(value = "users:username", key = "#username", unless = "#result == null")
    public User getByUsername(final String username) {
        log.info("根据用户名查询用户, username={}", username);

        if (StringUtils.isBlank(username)) {
            return null;
        }

        return userMapper.findByUsername(username);
    }

    @Override
    @Cacheable(value = "users:email", key = "#email", unless = "#result == null")
    public User getByEmail(final String email) {
        log.info("根据邮箱查询用户, email={}", email);

        if (StringUtils.isBlank(email)) {
            return null;
        }

        return userMapper.findByEmail(email);
    }

    @Override
    public PageResult<User> listUsers(final Integer page, final Integer pageSize, final String keyword) {
        log.info("分页查询用户列表, page={}, pageSize={}, keyword={}", page, pageSize, keyword);

        final Page<User> pageParam = new Page<>(page, pageSize);

        final LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(keyword)) {
            queryWrapper.and(w -> w
                .like(User::getUsername, keyword)
                .or().like(User::getEmail, keyword)
                .or().like(User::getRealName, keyword)
            );
        }
        queryWrapper.orderByDesc(User::getCreateTime);

        final IPage<User> result = userMapper.selectPage(pageParam, queryWrapper);

        log.info("查询用户列表成功, total={}", result.getTotal());
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    @Override
    public List<User> listAll() {
        log.info("查询所有用户");
        return userMapper.selectList(new LambdaQueryWrapper<User>()
            .orderByDesc(User::getCreateTime));
    }

    @Override
    public long countByOrganizationId(final Long organizationId) {
        log.debug("统计组织成员数量, organizationId={}", organizationId);
        return userMapper.selectCount(new LambdaQueryWrapper<User>()
            .eq(User::getOrganizationId, organizationId)
            .isNull(User::getDeleted));
    }

    @Override
    public List<User> listByOrganizationId(final Long organizationId) {
        log.debug("查询组织成员列表, organizationId={}", organizationId);

        if (organizationId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "组织ID不能为空");
        }

        return userMapper.selectList(new LambdaQueryWrapper<User>()
            .eq(User::getOrganizationId, organizationId)
            .isNull(User::getDeleted));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(final User user) {
        log.info("创建用户, username={}", user.getUsername());

        validateUser(user, true);

        if (existsByUsername(user.getUsername())) {
            log.warn("用户名已存在, username={}", user.getUsername());
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS);
        }

        // 检查邮箱唯一性
        if (StringUtils.isNotBlank(user.getEmail()) && existsByEmail(user.getEmail())) {
            log.warn("邮箱已存在, email={}", user.getEmail());
            throw new BusinessException(ResultCode.PARAM_ERROR, "邮箱已被使用");
        }

        // F-002: 组织席位配额校验
        if (user.getOrganizationId() != null) {
            licenseService.assertSeatQuotaAvailable(user.getOrganizationId());
        }

        user.setPassword(passwordEncoder.encode(user.getPassword()));

        // 设置默认值
        if (user.getStatus() == null) {
            user.setStatus(1);
        }

        userMapper.insert(user);

        log.info("创建用户成功, id={}, username={}", user.getId(), user.getUsername());
        return user.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long register(final User user) {
        log.info("用户注册, username={}", user.getUsername());

        final Long userId = create(user);

        final Long defaultRoleId = userProperties.getDefaultRoleId();
        addRole(userId, defaultRoleId);

        log.info("用户注册成功, userId={}", userId);
        return userId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(final Long id, final User user) {
        log.info("更新用户信息, id={}", id);

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        if (!permissionService.canModifyUser(currentUserId, id)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权修改此用户信息");
        }

        final User existingUser = getByIdWithoutPermissionCheck(id);

        final String oldUsername = existingUser.getUsername();
        final String oldEmail = existingUser.getEmail();

        if (StringUtils.isNotBlank(user.getEmail())) {
            final User emailUser = getByEmail(user.getEmail());
            if (emailUser != null && !emailUser.getId().equals(id)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "邮箱已被使用");
            }
            existingUser.setEmail(user.getEmail());
        }
        if (StringUtils.isNotBlank(user.getPhone())) {
            existingUser.setPhone(user.getPhone());
        }
        if (StringUtils.isNotBlank(user.getRealName())) {
            existingUser.setRealName(user.getRealName());
        }
        if (StringUtils.isNotBlank(user.getAvatar())) {
            existingUser.setAvatar(user.getAvatar());
        }

        userMapper.updateById(existingUser);

        evictUserCache(id, oldUsername, oldEmail);

        if (user.getEmail() != null && !user.getEmail().equals(oldEmail)) {
            evictCacheByKey("users:email", user.getEmail());
        }
        if (user.getUsername() != null && !user.getUsername().equals(oldUsername)) {
            evictCacheByKey("users:username", user.getUsername());
        }

        log.info("更新用户信息成功, id={}", id);
    }

    /**
     * 内部方法：不进行权限检查的getById，用于内部调用
     */
    private User getByIdWithoutPermissionCheck(final Long id) {
        if (id == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "用户ID不能为空");
        }

        final User user = userMapper.selectById(id);
        if (user == null || user.getDeleted()) {
            log.warn("用户不存在, id={}", id);
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        return user;
    }

    /**
     * 清除用户相关缓存
     */
    private void evictUserCache(final Long userId, final String username, final String email) {
        evictCacheByKey("users:id", userId);
        if (username != null) {
            evictCacheByKey("users:username", username);
        }
        if (email != null) {
            evictCacheByKey("users:email", email);
        }
        evictCacheByKey("userRoles", userId);
        evictCacheByKey("userPermissions", userId);
    }

    /**
     * 清除指定缓存键
     */
    private void evictCacheByKey(final String cacheName, final Object key) {
        try {
            final Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.evict(key);
                log.debug("清除缓存: cacheName={}, key={}", cacheName, key);
            }
        } catch (Exception e) {
            log.warn("清除缓存失败: cacheName={}, key={}, error={}", cacheName, key, e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "users:id", key = "#id")
    public void updatePassword(final Long id, final String oldPassword, final String newPassword) {
        log.info("修改密码, userId={}", id);

        // Get current user
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // Users can only change their own password
        if (!currentUserId.equals(id)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能修改自己的密码");
        }

        // 参数验证
        if (StringUtils.isBlank(oldPassword) || StringUtils.isBlank(newPassword)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "密码不能为空");
        }

        // SP-4 S11: 校验新密码强度
        passwordService.validatePasswordStrength(newPassword,
                userProperties.getPasswordMinLength(), userProperties.getPasswordMaxLength());

        // 检查用户是否存在
        final User user = getByIdWithoutPermissionCheck(id);

        // 验证旧密码
        if (!verifyPassword(id, oldPassword)) {
            log.warn("旧密码错误, userId={}", id);
            throw new BusinessException(ResultCode.PARAM_ERROR, "旧密码错误");
        }

        // 加密新密码并保存
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);

        // 清除缓存以防缓存不一致
        evictUserCache(user.getId(), user.getUsername(), user.getEmail());

        // #7 修复: 改密成功后吊销该用户既有活跃会话（旧 JWT 立即失效，防止存活至自然过期）
        tokenBlacklistService.invalidateActiveSession(user.getId());

        log.info("修改密码成功, userId={}", id);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "users:id", key = "#id")
    public void resetPassword(final Long id, final String newPassword) {
        log.info("重置密码, userId={}", id);

        // Get current user
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // Only SuperAdmin can reset other users' passwords
        if (!permissionService.isSuperAdmin(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有系统管理员才能重置用户密码");
        }

        // 参数验证
        if (StringUtils.isBlank(newPassword)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "密码不能为空");
        }

        // SP-4 S11: 校验新密码强度
        passwordService.validatePasswordStrength(newPassword,
                userProperties.getPasswordMinLength(), userProperties.getPasswordMaxLength());

        // 检查用户是否存在
        final User user = getByIdWithoutPermissionCheck(id);

        // 加密新密码并保存
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);

        // 清除缓存以防缓存不一致
        evictUserCache(user.getId(), user.getUsername(), user.getEmail());

        // #7 修复: 管理员重置密码后吊销目标用户既有活跃会话
        tokenBlacklistService.invalidateActiveSession(user.getId());

        log.info("重置密码成功, userId={}", id);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "users:id", key = "#id")
    public String resetPasswordToRandom(final Long id) {
        log.info("重置密码为随机强密码, userId={}", id);
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        if (!permissionService.isSuperAdmin(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有系统管理员才能重置用户密码");
        }
        final User user = getByIdWithoutPermissionCheck(id);
        final String plain = generateStrongPassword();
        user.setPassword(passwordEncoder.encode(plain));
        userMapper.updateById(user);
        evictUserCache(user.getId(), user.getUsername(), user.getEmail());
        // #7 修复: 随机密码重置后吊销目标用户既有活跃会话
        tokenBlacklistService.invalidateActiveSession(user.getId());
        log.info("随机密码重置成功, userId={}", id);
        return plain;
    }

    /** SP-4 S10: 生成满足强度校验的随机密码,循环≤10次防 SecureRandom 偶发被拒(避 V1.2 踩坑) */
    private String generateStrongPassword() {
        final int minLen = userProperties.getPasswordMinLength();
        final int maxLen = userProperties.getPasswordMaxLength();
        final int len = Math.min(Math.max(minLen + 2, 12), maxLen);
        for (int i = 0; i < 10; i++) {
            final String candidate = PasswordGenerator.generate(len);
            try {
                passwordService.validatePasswordStrength(candidate, minLen, maxLen);
                return candidate;
            } catch (BusinessException ignored) {
                // 强度校验未过(偶发,如随机恰含连续/重复字符),重试
            }
        }
        throw new BusinessException(ResultCode.OPERATION_FAILED, "无法生成符合条件的强密码,请重试");
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "users:id", key = "#id")
    public void resetPasswordByVerification(final Long id, final String newPassword) {
        log.info("通过验证码重置密码, userId={}", id);

        // 参数验证
        if (StringUtils.isBlank(newPassword)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "密码不能为空");
        }

        // SP-4 S11: 校验新密码强度
        passwordService.validatePasswordStrength(newPassword,
                userProperties.getPasswordMinLength(), userProperties.getPasswordMaxLength());

        // 检查用户是否存在
        final User user = getByIdWithoutPermissionCheck(id);

        // 加密新密码并保存
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);

        // 清除缓存以防缓存不一致
        evictUserCache(user.getId(), user.getUsername(), user.getEmail());

        // #7 修复: 验证码重置密码后吊销该用户既有活跃会话（防止持有旧 token 的攻击者继续操作）
        tokenBlacklistService.invalidateActiveSession(user.getId());

        log.info("通过验证码重置密码成功, userId={}", id);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "users:id", key = "#id")
    public void updateStatus(final Long id, final Integer status) {
        log.info("更新用户状态, userId={}, status={}", id, status);

        // Get current user
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // Only SuperAdmin can update user status
        if (!permissionService.isSuperAdmin(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有系统管理员才能修改用户状态");
        }

        // 参数验证
        if (status == null || status < 0 || status > 2) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "状态值无效");
        }

        // 检查用户是否存在
        final User user = getByIdWithoutPermissionCheck(id);

        // 更新状态
        user.setStatus(status);
        userMapper.updateById(user);

        log.info("更新用户状态成功, userId={}, status={}", id, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "users:id", key = "#id")
    public void updateLastLogin(final Long id, final String ip) {
        log.info("更新最后登录信息, userId={}, ip={}", id, ip);

        try {
            final User user = new User();
            user.setId(id);
            user.setLastLoginTime(LocalDateTime.now());
            user.setLastLoginIp(ip);
            userMapper.updateById(user);

            log.info("更新最后登录信息成功, userId={}", id);
        } catch (Exception e) {
            log.error("更新最后登录信息失败, userId={}", id, e);
            // 不抛出异常,避免影响登录流程
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(final Long id) {
        log.info("删除用户, id={}", id);

        // Get current user
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // Only SuperAdmin can delete users
        if (!permissionService.isSuperAdmin(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有系统管理员才能删除用户");
        }

        // 检查用户是否存在
        final User user = getByIdWithoutPermissionCheck(id);

        // 逻辑删除
        userMapper.deleteById(id);

        // 清除缓存
        evictUserCache(id, user.getUsername(), user.getEmail());

        log.info("删除用户成功, id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(final List<Long> ids) {
        log.info("批量删除用户, ids={}", ids);

        // Get current user
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // Only SuperAdmin can batch delete users
        if (!permissionService.isSuperAdmin(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有系统管理员才能批量删除用户");
        }

        if (ids == null || ids.isEmpty()) {
            return 0;
        }

        // 先获取用户信息用于清除缓存
        final Map<Long, User> users = getByIds(ids);

        final int count = userMapper.delete(new LambdaQueryWrapper<User>().in(User::getId, ids));

        // 清除缓存
        users.values().forEach(user ->
            evictUserCache(user.getId(), user.getUsername(), user.getEmail())
        );

        log.info("批量删除用户成功, count={}", count);
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(final Long userId, final List<Long> roleIds) {
        log.info("为用户分配角色, userId={}, roleIds={}", userId, roleIds);

        // Get current user
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // Only SuperAdmin can assign roles
        if (!permissionService.isSuperAdmin(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有系统管理员才能分配用户角色");
        }

        // 检查用户是否存在
        getByIdWithoutPermissionCheck(userId);

        // 验证角色是否存在
        if (roleIds != null && !roleIds.isEmpty()) {
            for (final Long roleId : roleIds) {
                final Role role = roleMapper.selectById(roleId);
                if (role == null || role.getDeleted()) {
                    log.warn("角色不存在或已删除, roleId={}", roleId);
                    throw new BusinessException(ResultCode.PARAM_ERROR, "角色不存在: " + roleId);
                }
                // 检查角色状态
                if (role.getStatus() != null && role.getStatus() != 0) {
                    log.warn("角色已禁用, roleId={}, status={}", roleId, role.getStatus());
                    throw new BusinessException(ResultCode.PARAM_ERROR, "角色已禁用: " + role.getRoleName());
                }
            }
        }

        // 先删除现有角色
        userRoleMapper.deleteByUserId(userId);

        // 批量插入新角色
        if (roleIds != null && !roleIds.isEmpty()) {
            final List<UserRole> userRoles = new ArrayList<>();
            for (final Long roleId : roleIds) {
                final UserRole userRole = new UserRole();
                userRole.setUserId(userId);
                userRole.setRoleId(roleId);
                userRole.setCreateTime(LocalDateTime.now());
                userRoles.add(userRole);
            }
            userRoleMapper.batchInsert(userRoles);
        }

        // 清除用户角色和权限缓存
        evictCacheByKey("userRoles", userId);
        evictCacheByKey("userPermissions", userId);

        log.info("分配角色成功, userId={}, roleCount={}", userId, roleIds == null ? 0 : roleIds.size());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRole(final Long userId, final Long roleId) {
        log.info("为用户添加角色, userId={}, roleId={}", userId, roleId);

        // 检查用户是否存在
        getByIdWithoutPermissionCheck(userId);

        // 验证角色是否存在
        final Role role = roleMapper.selectById(roleId);
        if (role == null || role.getDeleted()) {
            log.warn("角色不存在或已删除, roleId={}", roleId);
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色不存在: " + roleId);
        }

        // 检查角色状态
        if (role.getStatus() != null && role.getStatus() != 0) {
            log.warn("角色已禁用, roleId={}, status={}", roleId, role.getStatus());
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色已禁用: " + role.getRoleName());
        }

        // 检查是否已有该角色
        if (userRoleMapper.existsByUserIdAndRoleId(userId, roleId)) {
            log.warn("用户已拥有该角色, userId={}, roleId={}", userId, roleId);
            return;
        }

        // 添加角色
        final UserRole userRole = new UserRole();
        userRole.setUserId(userId);
        userRole.setRoleId(roleId);
        userRole.setCreateTime(LocalDateTime.now());
        userRoleMapper.insert(userRole);

        // 清除用户角色和权限缓存
        evictCacheByKey("userRoles", userId);
        evictCacheByKey("userPermissions", userId);

        log.info("添加角色成功, userId={}, roleId={}", userId, roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeRole(final Long userId, final Long roleId) {
        log.info("移除用户角色, userId={}, roleId={}", userId, roleId);

        // 删除角色关联
        final LambdaQueryWrapper<UserRole> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserRole::getUserId, userId)
                   .eq(UserRole::getRoleId, roleId);
        userRoleMapper.delete(queryWrapper);

        // 清除用户角色和权限缓存
        evictCacheByKey("userRoles", userId);
        evictCacheByKey("userPermissions", userId);

        log.info("移除角色成功, userId={}, roleId={}", userId, roleId);
    }

    @Override
    @Cacheable(value = "userRoles", key = "#userId")
    public List<Role> getUserRoles(final Long userId) {
        log.info("查询用户角色, userId={}", userId);

        final List<Role> roles = roleMapper.findByUserId(userId);

        log.info("查询用户角色成功, userId={}, roleCount={}", userId, roles.size());
        return roles;
    }

    @Override
    @Cacheable(value = "userPermissions", key = "#userId")
    public List<Permission> getUserPermissions(final Long userId) {
        log.info("查询用户权限, userId={}", userId);

        final List<Permission> permissions = permissionMapper.findByUserId(userId);

        log.info("查询用户权限成功, userId={}, permissionCount={}", userId, permissions.size());
        return permissions;
    }

    @Override
    public boolean hasPermission(final Long userId, final String permissionCode) {
        log.debug("检查用户权限, userId={}, permissionCode={}", userId, permissionCode);

        if (StringUtils.isBlank(permissionCode)) {
            return false;
        }

        final List<Permission> permissions = getUserPermissions(userId);
        return permissions.stream()
            .anyMatch(p -> permissionCode.equals(p.getPermissionCode()));
    }

    @Override
    public boolean hasRole(final Long userId, final String roleCode) {
        log.debug("检查用户角色, userId={}, roleCode={}", userId, roleCode);

        if (StringUtils.isBlank(roleCode)) {
            return false;
        }

        final List<Role> roles = getUserRoles(userId);
        return roles.stream()
            .anyMatch(r -> roleCode.equals(r.getRoleCode()));
    }

    @Override
    public boolean verifyPassword(final Long userId, final String password) {
        log.debug("验证用户密码, userId={}", userId);

        if (StringUtils.isBlank(password)) {
            return false;
        }

        final User user = getById(userId);
        return passwordEncoder.matches(password, user.getPassword());
    }

    @Override
    public boolean existsByUsername(final String username) {
        return !StringUtils.isBlank(username) && userMapper.existsByUsername(username) > 0;
    }

    @Override
    public boolean existsByEmail(final String email) {
        return !StringUtils.isBlank(email) && userMapper.existsByEmail(email) > 0;
    }

    /**
     * 验证用户信息
     *
     * @param user 用户实体
     * @param isCreate 是否为创建操作
     */
    private void validateUser(final User user, final boolean isCreate) {
        if (user == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "用户信息不能为空");
        }

        if (isCreate) {
            if (StringUtils.isBlank(user.getUsername())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "用户名不能为空");
            }
            if (StringUtils.isBlank(user.getPassword())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "密码不能为空");
            }
        }

        // 验证用户名长度
        if (StringUtils.isNotBlank(user.getUsername()) &&
            (user.getUsername().length() < userProperties.getUsernameMinLength() || 
             user.getUsername().length() > userProperties.getUsernameMaxLength())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, 
                "用户名长度必须在" + userProperties.getUsernameMinLength() + 
                "-" + userProperties.getUsernameMaxLength() + "之间");
        }

        // 验证密码强度
        if (isCreate && StringUtils.isNotBlank(user.getPassword())) {
            passwordService.validatePasswordStrength(
                user.getPassword(),
                userProperties.getPasswordMinLength(),
                userProperties.getPasswordMaxLength()
            );
        }
    }
}
