package com.promanage.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.UserEventBatchRequest;
import com.promanage.service.dto.request.UserEventPayloadRequest;
import com.promanage.service.entity.UserEvent;
import com.promanage.service.mapper.UserEventMapper;
import com.promanage.service.service.IUserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserEventServiceImplTest {

    @Mock
    private UserEventMapper userEventMapper;

    @Mock
    private IUserService userService;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private UserEventServiceImpl userEventService;

    @Test
    @DisplayName("ingestBatch 写入成功并绑定组织用户")
    void ingestBatch_success() throws Exception {
        User user = new User();
        user.setId(7L);
        user.setOrganizationId(99L);
        when(userService.getById(7L)).thenReturn(user);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"k\":\"v\"}");
        when(userEventMapper.insert(any(UserEvent.class))).thenReturn(1);

        UserEventPayloadRequest payload = new UserEventPayloadRequest();
        payload.setEventName("document_created");
        payload.setTeamId(12L);
        payload.setProperties(Map.of("k", "v"));
        payload.setOccurredAt(LocalDateTime.of(2026, 5, 21, 9, 0, 0));

        UserEventBatchRequest request = new UserEventBatchRequest();
        request.setSource("web");
        request.setEvents(List.of(payload));

        long accepted = userEventService.ingestBatch(request, 7L);
        assertEquals(1L, accepted);

        ArgumentCaptor<UserEvent> captor = ArgumentCaptor.forClass(UserEvent.class);
        verify(userEventMapper).insert(captor.capture());
        UserEvent saved = captor.getValue();
        assertEquals(99L, saved.getOrganizationId());
        assertEquals(7L, saved.getUserId());
        assertEquals(12L, saved.getTeamId());
        assertEquals("document_created", saved.getEventName());
        assertEquals("web", saved.getSource());
        assertEquals("{\"k\":\"v\"}", saved.getPropertiesJson());
        assertNotNull(saved.getReceivedAt());
    }

    @Test
    @DisplayName("ingestBatch 超过最大批量时失败")
    void ingestBatch_tooManyEvents() {
        UserEventBatchRequest request = new UserEventBatchRequest();
        UserEventPayloadRequest payload = new UserEventPayloadRequest();
        payload.setEventName("task_completed");
        request.setEvents(Collections.nCopies(1001, payload));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userEventService.ingestBatch(request, 7L));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("ingestBatch 未登录时失败")
    void ingestBatch_unauthorized() {
        UserEventPayloadRequest payload = new UserEventPayloadRequest();
        payload.setEventName("task_completed");
        UserEventBatchRequest request = new UserEventBatchRequest();
        request.setEvents(List.of(payload));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userEventService.ingestBatch(request, null));
        assertEquals(ResultCode.UNAUTHORIZED.getCode(), ex.getCode());
    }
}
