package com.promanage.dto.mapper;

import com.promanage.common.entity.User;
import com.promanage.dto.OrganizationMemberDTO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    OrganizationMemberDTO toOrganizationMember(User entity);
}
