package com.promanage.api.mapper;

import com.promanage.api.dto.response.RoleResponse;
import com.promanage.service.entity.Role;
import org.mapstruct.Mapper;

import java.util.List;

/**
 * 角色响应 DTO 转换器
 * <p>
 * 将 Role 实体转换为 RoleResponse。Role 继承 BaseEntity（提供 id/createTime/updateTime）。
 * RoleResponse 中 type/permissions/permissionIds/userCount 不在 entity 中，忽略由调用方按需填充。
 * </p>
 */
@Mapper(componentModel = "spring")
public interface RoleDtoMapper {

    @org.mapstruct.Mapping(target = "type", ignore = true)
    @org.mapstruct.Mapping(target = "permissions", ignore = true)
    @org.mapstruct.Mapping(target = "permissionIds", ignore = true)
    @org.mapstruct.Mapping(target = "userCount", ignore = true)
    RoleResponse toDto(Role role);

    List<RoleResponse> toDtoList(List<Role> roles);
}
