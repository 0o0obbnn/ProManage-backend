package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.common.entity.User;
import com.promanage.service.entity.Role;
import com.promanage.service.entity.Permission;
import com.promanage.service.mapper.UserMapper;
import com.promanage.service.mapper.RoleMapper;
import com.promanage.service.mapper.PermissionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.infrastructure.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.mockito.MockedStatic;
import java.util.Optional;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.cache.CacheManager;
import com.promanage.common.config.UserProperties;
import com.promanage.service.IPasswordService;
import com.promanage.service.ILicenseService;

/**
 * UserServiceImpl 单元测试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserServiceImpl 单元测试")
class UserServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private com.promanage.service.mapper.RoleMapper roleMapper;

    @Mock
    private com.promanage.service.mapper.PermissionMapper permissionMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserProperties userProperties;

    @Mock
    private CacheManager cacheManager;

    @Mock
    private IPasswordService passwordService;

    @Mock
    private ILicenseService licenseService;

    @Mock
    private com.promanage.service.IPermissionService permissionService;

    @Mock
    private com.promanage.infrastructure.security.TokenBlacklistService tokenBlacklistService;

    @InjectMocks
    private UserServiceImpl userService;

    private User testUser;
    private MockedStatic<SecurityUtils> securityUtilsMockedStatic;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setPassword("encodedPassword");
        testUser.setEmail("test@example.com");
        testUser.setDeleted(false);

        securityUtilsMockedStatic = mockStatic(SecurityUtils.class);
        securityUtilsMockedStatic.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

        // Mock permission check for getById
        lenient().when(permissionService.isSuperAdmin(anyLong())).thenReturn(false);
        lenient().when(userProperties.getUsernameMinLength()).thenReturn(3);
        lenient().when(userProperties.getUsernameMaxLength()).thenReturn(50);
        lenient().when(userProperties.getPasswordMinLength()).thenReturn(6);
        lenient().when(userProperties.getPasswordMaxLength()).thenReturn(20);
    }

    @AfterEach
    void tearDown() {
        securityUtilsMockedStatic.close();
    }

    @Test
    @DisplayName("should get user by id successfully")
    void shouldGetUserById_whenUserExists() {
        // given
        Long userId = 1L;
        when(userMapper.selectById(userId)).thenReturn(testUser);

        // when
        User result = userService.getById(userId);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(userId);
        verify(userMapper).selectById(userId);
    }

    @Test
    @DisplayName("should throw exception when user not found")
    void shouldThrowException_whenUserNotFound() {
        // given
        Long userId = 999L;
        // Mock getCurrentUserId to return the user themselves so we pass the permission check
        securityUtilsMockedStatic.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(999L));
        when(userMapper.selectById(userId)).thenReturn(null);

        // when & then
        assertThatThrownBy(() -> userService.getById(userId))
                .isInstanceOf(BusinessException.class);

        verify(userMapper).selectById(userId);
    }

    @Test
    @DisplayName("should get users by ids successfully")
    void shouldGetUsersByIds_whenAllUsersExist() {
        // given
        User user1 = new User();
        user1.setId(1L);
        user1.setUsername("user1");
        user1.setDeleted(false);

        User user2 = new User();
        user2.setId(2L);
        user2.setUsername("user2");
        user2.setDeleted(false);

        List<Long> ids = Arrays.asList(1L, 2L);
        List<User> users = Arrays.asList(user1, user2);

        when(userMapper.selectList(any())).thenReturn(users);

        // when
        Map<Long, User> result = userService.getByIds(ids);

        // then
        assertThat(result).isNotNull();
        assertThat(result).hasSize(2);
        assertThat(result.get(1L).getUsername()).isEqualTo("user1");
        assertThat(result.get(2L).getUsername()).isEqualTo("user2");
        verify(userMapper).selectList(any());
    }

    @Test
    @DisplayName("should filter out deleted users")
    void shouldFilterDeletedUsers_whenGettingByIds() {
        // given
        User user1 = new User();
        user1.setId(1L);
        user1.setDeleted(false);

        User user2 = new User();
        user2.setId(2L);
        user2.setDeleted(true); // Deleted

        List<Long> ids = Arrays.asList(1L, 2L);
        List<User> users = Arrays.asList(user1, user2);

        when(userMapper.selectList(any())).thenReturn(users);

        // when
        Map<Long, User> result = userService.getByIds(ids);

        // then
        assertThat(result).hasSize(1);
        assertThat(result).containsKey(1L);
        assertThat(result).doesNotContainKey(2L);
    }

    // --- P0-1 Bug Fix Tests: JWT authority loss (ROLE_USER hardcode) ---

    @Test
    @DisplayName("loadUserByUsername should return ROLE_ADMIN when user has ADMIN role")
    void shouldLoadAdminRoleAuthorities_whenUserHasAdminRole() {
        // given - a user with ADMIN role
        User adminUser = new User();
        adminUser.setId(10L);
        adminUser.setUsername("admin");
        adminUser.setPassword("encoded");
        adminUser.setStatus(1);
        adminUser.setOrganizationId(1L);

        Role adminRole = new Role();
        adminRole.setId(1L);
        adminRole.setRoleCode("ADMIN");
        adminRole.setRoleName("Administrator");

        when(userMapper.findByUsername("admin")).thenReturn(adminUser);
        when(roleMapper.findByUserId(10L)).thenReturn(List.of(adminRole));
        when(permissionMapper.findByUserId(10L)).thenReturn(Collections.emptyList());

        // when
        UserDetails userDetails = userService.loadUserByUsername("admin");

        // then
        assertThat(userDetails).isInstanceOf(CustomUserDetails.class);
        assertThat(userDetails.getAuthorities())
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_ADMIN"));
    }

    @Test
    @DisplayName("loadUserByUsername should return both roles and permissions as authorities")
    void shouldLoadRolesAndPermissions_whenUserHasBoth() {
        // given
        User user = new User();
        user.setId(20L);
        user.setUsername("manager");
        user.setPassword("encoded");
        user.setStatus(1);
        user.setOrganizationId(1L);

        Role managerRole = new Role();
        managerRole.setId(2L);
        managerRole.setRoleCode("MANAGER");
        managerRole.setRoleName("Manager");

        Permission docCreate = new Permission();
        docCreate.setId(1L);
        docCreate.setPermissionCode("document:create");

        Permission docDelete = new Permission();
        docDelete.setId(2L);
        docDelete.setPermissionCode("document:delete");

        when(userMapper.findByUsername("manager")).thenReturn(user);
        when(roleMapper.findByUserId(20L)).thenReturn(List.of(managerRole));
        when(permissionMapper.findByUserId(20L)).thenReturn(List.of(docCreate, docDelete));

        // when
        UserDetails userDetails = userService.loadUserByUsername("manager");

        // then
        assertThat(userDetails.getAuthorities())
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_MANAGER"))
                .anyMatch(auth -> auth.getAuthority().equals("document:create"))
                .anyMatch(auth -> auth.getAuthority().equals("document:delete"));
    }

    @Test
    @DisplayName("loadUserByUsername should return only ROLE_USER when user has no roles assigned")
    void shouldReturnDefaultRole_whenUserHasNoRoles() {
        // given
        User plainUser = new User();
        plainUser.setId(30L);
        plainUser.setUsername("plainuser");
        plainUser.setPassword("encoded");
        plainUser.setStatus(1);
        plainUser.setOrganizationId(1L);

        when(userMapper.findByUsername("plainuser")).thenReturn(plainUser);
        when(roleMapper.findByUserId(30L)).thenReturn(Collections.emptyList());
        // No permissionMapper stub needed: when roles is empty, loadUserAuthorities
        // returns early with ROLE_USER and never queries permissions.

        // when
        UserDetails userDetails = userService.loadUserByUsername("plainuser");

        // then - should fallback to ROLE_USER
        assertThat(userDetails.getAuthorities())
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_USER"));
    }

    @Test
    @DisplayName("loadUserByUsername should throw UsernameNotFoundException for unknown user")
    void shouldThrowUsernameNotFound_whenUserDoesNotExist() {
        // given
        when(userMapper.findByUsername("ghost")).thenReturn(null);

        // when / then
        assertThatThrownBy(() -> userService.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("ghost");
    }

    @Test
    @DisplayName("create should check license quota when organizationId exists")
    void shouldCheckLicenseQuota_whenCreateUserInOrganization() {
        User user = new User();
        user.setUsername("newuser");
        user.setPassword("plain");
        user.setEmail("new@example.com");
        user.setOrganizationId(2L);

        when(passwordEncoder.encode("plain")).thenReturn("encoded");
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User inserted = invocation.getArgument(0);
            inserted.setId(88L);
            return 1;
        });

        Long userId = userService.create(user);

        assertThat(userId).isEqualTo(88L);
        verify(licenseService).assertSeatQuotaAvailable(2L);
    }

    @Test
    @DisplayName("create should skip license quota check when organizationId is null")
    void shouldSkipLicenseQuotaCheck_whenCreateUserWithoutOrganization() {
        User user = new User();
        user.setUsername("globaluser");
        user.setPassword("plain");
        user.setEmail("global@example.com");

        when(passwordEncoder.encode("plain")).thenReturn("encoded");
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User inserted = invocation.getArgument(0);
            inserted.setId(99L);
            return 1;
        });

        userService.create(user);

        verify(licenseService, never()).assertSeatQuotaAvailable(any());
    }
}
