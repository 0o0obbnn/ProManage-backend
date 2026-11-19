package com.promanage.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.UserEventBatchRequest;
import com.promanage.service.dto.request.UserEventPayloadRequest;
import com.promanage.service.entity.UserEvent;
import com.promanage.service.mapper.UserEventMapper;
import com.promanage.service.IUserEventService;
import com.promanage.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 用户行为埋点服务实现
 */
@Service
@RequiredArgsConstructor
public class UserEventServiceImpl implements IUserEventService {

    private static final int MAX_BATCH_SIZE = 1000;
    private static final Set<String> ALLOWED_SOURCES = Set.of("api", "web", "mobile");

    private final UserEventMapper userEventMapper;
    private final IUserService userService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long ingestBatch(final UserEventBatchRequest request, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (request == null || request.getEvents() == null || request.getEvents().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "events不能为空");
        }
        if (request.getEvents().size() > MAX_BATCH_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "events数量不能超过1000");
        }

        final User currentUser = userService.getById(userId);
        if (currentUser == null || currentUser.getOrganizationId() == null) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "无法识别当前用户组织");
        }

        final String source = normalizeSource(request.getSource());
        long accepted = 0;
        for (final UserEventPayloadRequest payload : request.getEvents()) {
            final UserEvent event = new UserEvent();
            event.setOrganizationId(currentUser.getOrganizationId());
            event.setTeamId(payload.getTeamId());
            event.setUserId(userId);
            event.setEventName(payload.getEventName());
            event.setPropertiesJson(toJson(payload.getProperties()));
            event.setSource(source);
            event.setOccurredAt(payload.getOccurredAt() != null ? payload.getOccurredAt() : LocalDateTime.now());
            event.setReceivedAt(LocalDateTime.now());
            userEventMapper.insert(event);
            accepted++;
        }
        return accepted;
    }

    private String normalizeSource(final String source) {
        if (StringUtils.isBlank(source)) {
            return "api";
        }
        final String normalized = source.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_SOURCES.contains(normalized)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "source仅支持 api/web/mobile");
        }
        return normalized;
    }

    private String toJson(final Map<String, Object> properties) {
        final Map<String, Object> safeProperties = properties == null ? Collections.emptyMap() : properties;
        try {
            return objectMapper.writeValueAsString(safeProperties);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "事件属性序列化失败", e);
        }
    }
}
