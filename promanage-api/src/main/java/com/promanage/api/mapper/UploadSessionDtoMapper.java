package com.promanage.api.mapper;

import com.promanage.api.dto.response.UploadSessionResponse;
import org.mapstruct.Mapper;

/**
 * 上传会话响应 DTO 转换器
 * <p>
 * 将 service 层的 UploadSessionResponse 转换为 api 层的 UploadSessionResponse。
 * 两份 DTO 字段完全一致，MapStruct 按字段名自动映射。
 * </p>
 */
@Mapper(componentModel = "spring")
public interface UploadSessionDtoMapper {

    UploadSessionResponse toDto(com.promanage.service.dto.response.UploadSessionResponse response);
}
