package com.promanage.api.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.request.UserEventBatchRequest;
import com.promanage.service.dto.request.UserEventPayloadRequest;
import com.promanage.service.service.IUserEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class EventIngestControllerTest {

    private MockMvc mockMvc;

    @Mock
    private IUserEventService userEventService;

    @InjectMocks
    private EventIngestController eventIngestController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(eventIngestController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/events/batch returns accepted count")
    void ingestBatch_returnsAccepted() throws Exception {
        when(userEventService.ingestBatch(any(UserEventBatchRequest.class), eq(7L))).thenReturn(1L);

        UserEventPayloadRequest payload = new UserEventPayloadRequest();
        payload.setEventName("document_created");
        UserEventBatchRequest request = new UserEventBatchRequest();
        request.setSource("web");
        request.setEvents(List.of(payload));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(7L));

            mockMvc.perform(post("/api/v1/events/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.received").value(1))
                    .andExpect(jsonPath("$.data.accepted").value(1))
                    .andExpect(jsonPath("$.data.source").value("web"));
        }

        verify(userEventService).ingestBatch(any(UserEventBatchRequest.class), eq(7L));
    }
}
