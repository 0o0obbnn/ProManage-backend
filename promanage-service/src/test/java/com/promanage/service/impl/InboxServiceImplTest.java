package com.promanage.service.impl;

import com.promanage.common.result.PageResult;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.NotificationMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.IChangeRequestService;
import com.promanage.service.IInboxService;
import com.promanage.service.IUserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InboxServiceImplTest {

    @Mock
    private TaskMapper taskMapper;
    @Mock
    private NotificationMapper notificationMapper;
    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private IChangeRequestService changeRequestService;
    @Mock
    private IUserService userService;

    @InjectMocks
    private InboxServiceImpl inboxService;

    @Test
    @DisplayName("should list mixed inbox items")
    void shouldListMixedInboxItems() {
        Task task = new Task();
        task.setId(11L);
        task.setTitle("Task A");
        task.setPriority(3);
        task.setStatus(0);
        task.setCreateTime(LocalDateTime.now().minusHours(2));

        Notification notification = new Notification();
        notification.setId(22L);
        notification.setTitle("Notify A");
        notification.setIsRead(false);
        notification.setCreateTime(LocalDateTime.now().minusHours(1));

        ChangeRequest changeRequest = new ChangeRequest();
        changeRequest.setId(33L);
        changeRequest.setTitle("CR A");
        changeRequest.setPriority(4);
        changeRequest.setCreateTime(LocalDateTime.now());

        when(taskMapper.selectList(any())).thenReturn(List.of(task));
        when(notificationMapper.selectList(any())).thenReturn(List.of(notification));
        when(changeRequestService.listChangeRequests(
                any(), any(), any(), any(), any(), any(), any(), any(), eq(1L), any(), any()
        )).thenReturn(PageResult.of(List.of(changeRequest), 1L, 1, 200));

        PageResult<Map<String, Object>> result = inboxService.listInboxItems(1L, 1, 20, null, null, null, null);

        assertEquals(3, result.getTotal());
        assertEquals("APPROVAL", result.getList().get(0).get("type"));
    }

    @Test
    @DisplayName("should batch mark notifications as read")
    void shouldBatchMarkNotificationsRead() {
        when(notificationMapper.markAsReadBatch(any(), eq(1L))).thenReturn(2);

        IInboxService.BatchActionResult result = inboxService.batchMarkRead(1L, List.of(1L, 2L));

        assertTrue(result.isSuccess());
        assertEquals(2, result.getAffectedCount());
    }

    @Test
    @DisplayName("should list approval queue")
    void shouldListApprovalQueue() {
        ChangeRequest changeRequest = new ChangeRequest();
        changeRequest.setId(77L);
        changeRequest.setTitle("Approval A");
        changeRequest.setPriority(3);
        changeRequest.setReviewerId(1L);
        changeRequest.setCreateTime(LocalDateTime.now());

        when(changeRequestService.listPendingApprovalChangeRequests(1L, 1, 20))
                .thenReturn(PageResult.of(List.of(changeRequest), 1L, 1, 20));
        when(userService.getById(1L)).thenReturn(null);

        PageResult<Map<String, Object>> page = inboxService.listApprovals(1L, 1, 20, null);

        assertEquals(1L, page.getTotal());
        assertEquals(77L, page.getList().get(0).get("id"));
    }
}
