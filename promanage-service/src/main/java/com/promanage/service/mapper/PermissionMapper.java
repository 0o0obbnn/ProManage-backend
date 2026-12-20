package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.Permission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 权限Mapper接口
 *
 * @author ProManage Team
 * @date 2025-10-08
 */
@Mapper
public interface PermissionMapper extends BaseMapper<Permission> {
    
    /**
     * 根据权限编码查找权限
     * 
     * @param permissionCode 权限编码
     * @return 权限实体
     */
    Permission findByPermissionCode(@Param("permissionCode") String permissionCode);
    
    /**
     * 根据父级ID查找权限列表
     * 
     * @param parentId 父级ID
     * @return 权限列表
     */
    List<Permission> findByParentId(@Param("parentId") Long parentId);
    
    /**
     * 根据角色ID查找权限列表
     * 
     * @param roleId 角色ID
     * @return 权限列表
     */
    List<Permission> findByRoleId(@Param("roleId") Long roleId);
    
    /**
     * 根据用户ID查找权限列表
     * 
     * @param userId 用户ID
     * @return 权限列表
     */
    List<Permission> findByUserId(@Param("userId") Long userId);
}
