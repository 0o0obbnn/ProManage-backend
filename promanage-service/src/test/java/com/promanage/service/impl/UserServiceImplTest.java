package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.common.entity.User;
import com.promanage.service.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.promanage.infrastructure.security.SecurityUtils;
import org.junit.jupiter.api.AfterEach;
import org.mockito.MockedStatic;
import java.util.Optional;

/**
 * UserServiceImpl 单元测试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserServiceImpl 单元测试")
class UserServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private com.promanage.service.service.IPermissionService permissionService;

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
}
