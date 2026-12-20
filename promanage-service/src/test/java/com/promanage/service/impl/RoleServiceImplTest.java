package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.result.PageResult;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Role;
import com.promanage.service.mapper.PermissionMapper;
import com.promanage.service.mapper.RoleMapper;
import com.promanage.service.mapper.RolePermissionMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

    @Mock
    private RoleMapper roleMapper;
    @Mock
    private RolePermissionMapper rolePermissionMapper;
    @Mock
    private PermissionMapper permissionMapper;

    @InjectMocks
    private RoleServiceImpl roleService;

    @Test
    void getById_shouldReturnRole_whenExists() {
        Role role = new Role();
        role.setId(1L);
        role.setRoleName("Admin");
        role.setRoleCode("ROLE_ADMIN");
        role.setDeleted(false);

        when(roleMapper.selectById(1L)).thenReturn(role);

        Role result = roleService.getById(1L);

        assertNotNull(result);
        assertEquals("ROLE_ADMIN", result.getRoleCode());
    }

    @Test
    void getById_shouldThrowException_whenNotFound() {
        when(roleMapper.selectById(99L)).thenReturn(null);

        assertThrows(BusinessException.class, () -> roleService.getById(99L));
    }

    @Test
    void getByRoleCode_shouldReturnRole() {
        Role role = new Role();
        role.setId(1L);
        role.setRoleCode("ROLE_ADMIN");
        role.setDeleted(false);

        when(roleMapper.findByRoleCode("ROLE_ADMIN")).thenReturn(role);

        Role result = roleService.getByRoleCode("ROLE_ADMIN");

        assertNotNull(result);
        assertEquals("ROLE_ADMIN", result.getRoleCode());
    }

    @Test
    void listRoles_shouldReturnPage() {
        Page<Role> page = new Page<>(1, 10);
        page.setRecords(new ArrayList<>());
        page.setTotal(0);

        when(roleMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        PageResult<Role> result = roleService.listRoles(1, 10, "keyword");

        assertNotNull(result);
        assertEquals(0, result.getTotal());
    }

    @Test
    void listAll_shouldReturnList() {
        when(roleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());

        List<Role> result = roleService.listAll();

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }
}
