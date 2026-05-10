package com.promanage.api.mapper;

import com.promanage.api.dto.response.TagResponse;
import com.promanage.service.entity.Tag;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface TagDtoMapper {

    TagResponse toDto(Tag tag);

    List<TagResponse> toDtoList(List<Tag> tags);

    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    @Mapping(target = "deletedBy", ignore = true)
    @Mapping(target = "creatorId", ignore = true)
    @Mapping(target = "updaterId", ignore = true)
    @Mapping(target = "version", ignore = true)
    Tag toEntity(TagResponse response);
}
