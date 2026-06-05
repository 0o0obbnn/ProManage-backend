package com.promanage.integration;

import com.promanage.common.entity.User;
import com.promanage.service.entity.UserRole;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.mapper.PermissionMapper;
import com.promanage.service.mapper.RolePermissionMapper;
import com.promanage.service.mapper.UserMapper;
import com.promanage.service.mapper.UserRoleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * 集成测试基类
 * <p>
 * 提供集成测试的基础配置 and 通用方法
 * </p>
 *
 * @author ProManage Team
 * @date 2025-10-08
 */
@SpringBootTest
@ActiveProfiles("integration")
@Transactional
@EnabledIfSystemProperty(named = "run.integration.tests", matches = "true")
public abstract class BaseIntegrationTest {

    @Autowired
    protected UserMapper userMapper;

    @Autowired
    protected UserRoleMapper userRoleMapper;

    @Autowired
    protected RolePermissionMapper rolePermissionMapper;

    @Autowired
    protected PermissionMapper permissionMapper;


    @BeforeEach
    void setUp() {
        // 清理测试数据
        cleanTestData();
        // 设置默认租户为1，与 admin 用户所在的默认组织一致
        com.promanage.infrastructure.tenant.TenantContext.setTenantId(1L);
        // 设置默认认证用户为系统管理员(id=1)以通过 @PreAuthorize 及 SecurityUtils 校验
        java.util.Map<String, Object> principal = java.util.Map.of("userId", 1L);
        org.springframework.security.authentication.UsernamePasswordAuthenticationToken authentication =
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                principal,
                null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
            );
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    /**
     * 清理测试数据
     */
    protected void cleanTestData() {
        // 仅删除测试用户建立的角色关联，保留 admin (userId=1) 关联
        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>()
                .ne(UserRole::getUserId, 1L));
        // 仅删除测试创建的用户，保留 admin (id=1) 
        userMapper.delete(new LambdaQueryWrapper<User>()
                .ne(User::getId, 1L));
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        com.promanage.infrastructure.tenant.TenantContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }
}

