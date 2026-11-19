package com.promanage.dto.mapper;

import com.promanage.common.entity.User;
import com.promanage.common.enums.UserStatus;
import com.promanage.dto.OrganizationMemberDTO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    OrganizationMemberDTO toOrganizationMember(User entity);

    /**
     * MapStruct 自定义映射：Integer 状态码 -> UserStatus 枚举
     */
    default UserStatus map(final Integer status) {
        return UserStatus.getByCode(status);
    }
}
