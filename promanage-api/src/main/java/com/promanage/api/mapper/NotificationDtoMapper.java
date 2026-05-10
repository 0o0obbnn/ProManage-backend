package com.promanage.api.mapper;

import com.promanage.api.dto.response.NotificationResponse;
import com.promanage.service.entity.Notification;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface NotificationDtoMapper {

    @Mapping(target = "senderName", ignore = true)
    NotificationResponse toDto(Notification notification);

    List<NotificationResponse> toDtoList(List<Notification> notifications);
}
