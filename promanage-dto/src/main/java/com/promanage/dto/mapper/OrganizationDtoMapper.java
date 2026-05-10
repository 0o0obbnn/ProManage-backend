package com.promanage.dto.mapper;

import com.promanage.common.entity.Organization;
import com.promanage.dto.CreateOrganizationRequestDTO;
import com.promanage.dto.UpdateOrganizationRequestDTO;
import com.promanage.dto.OrganizationDTO;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface OrganizationDtoMapper {

    OrganizationDTO toDto(Organization entity);

    Organization toEntity(CreateOrganizationRequestDTO dto);

    void updateEntityFromDto(UpdateOrganizationRequestDTO dto, @MappingTarget Organization entity);
}
