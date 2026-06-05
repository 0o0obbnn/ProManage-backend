package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InboxServiceImpl implements IInboxService {

    private static final int MAX_SCAN_SIZE = 200;

    private final TaskMapper taskMapper;
    private final NotificationMapper notificationMapper;
    private final ChangeRequestMapper changeRequestMapper;
    private final IChangeRequestService changeRequestService;
    private final IUserService userService;

    @Override
    @org.springframework.cache.annotation.Cacheable(
            value = "inbox-list",
            key = "#userId + '_' + #page + '_' + #pageSize + '_' + (#type != null ? #type : '') + '_' + (#status != null ? #status : '') + '_' + (#priority != null ? #priority : '') + '_' + (#assignee != null ? #assignee : '')"
    )
    public PageResult<Map<String, Object>> listInboxItems(Long userId,
                                                           Integer page,
                                                           Integer pageSize,
                                                           String type,
                                                           String status,
                                                           String priority,
                                                           String assignee) {
        int safePage = page == null || page < 1 ? 1 : page;
        int safePageSize = pageSize == null || pageSize < 1 ? 20 : pageSize;

        if (assignee != null && !assignee.isBlank() && !"me".equalsIgnoreCase(assignee)) {
            return PageResult.of(List.of(), 0L, safePage, safePageSize);
        }

        if ("TASK".equalsIgnoreCase(type)) {
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<Task> taskPage = 
                    new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(safePage, safePageSize);
            LambdaQueryWrapper<Task> queryWrapper = new LambdaQueryWrapper<Task>()
                    .eq(Task::getAssigneeId, userId)
                    .eq(Task::getDeleted, false);

            if (status != null && !status.isBlank()) {
                if ("PENDING".equalsIgnoreCase(status)) {
                    queryWrapper.and(q -> q.eq(Task::getStatus, 0).or().eq(Task::getStatus, 5).or().isNull(Task::getStatus));
                } else if ("PROCESSING".equalsIgnoreCase(status)) {
                    queryWrapper.and(q -> q.eq(Task::getStatus, 1).or().eq(Task::getStatus, 2));
                } else if ("DONE".equalsIgnoreCase(status)) {
                    queryWrapper.eq(Task::getStatus, 3);
                } else if ("ARCHIVED".equalsIgnoreCase(status)) {
                    queryWrapper.eq(Task::getStatus, 4);
                } else {
                    return PageResult.of(List.of(), 0L, safePage, safePageSize);
                }
            }

            if (priority != null && !priority.isBlank()) {
                if ("LOW".equalsIgnoreCase(priority)) queryWrapper.eq(Task::getPriority, 1);
                else if ("MEDIUM".equalsIgnoreCase(priority)) queryWrapper.eq(Task::getPriority, 2);
                else if ("HIGH".equalsIgnoreCase(priority)) queryWrapper.eq(Task::getPriority, 3);
                else if ("CRITICAL".equalsIgnoreCase(priority)) queryWrapper.eq(Task::getPriority, 4);
                else return PageResult.of(List.of(), 0L, safePage, safePageSize);
            }

            queryWrapper.orderByDesc(Task::getCreateTime);
            taskMapper.selectPage(taskPage, queryWrapper);

            List<Map<String, Object>> list = taskPage.getRecords().stream()
                    .map(this::toTaskItem)
                    .map(this::stripInternalFields)
                    .collect(Collectors.toList());
            return PageResult.of(list, taskPage.getTotal(), safePage, safePageSize);

        } else if ("NOTIFICATION".equalsIgnoreCase(type)) {
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<Notification> notificationPage = 
                    new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(safePage, safePageSize);
            LambdaQueryWrapper<Notification> queryWrapper = new LambdaQueryWrapper<Notification>()
                    .eq(Notification::getUserId, userId)
                    .eq(Notification::getDeleted, false);

            if (status != null && !status.isBlank()) {
                if ("PENDING".equalsIgnoreCase(status)) {
                    queryWrapper.eq(Notification::getIsRead, false);
                } else if ("DONE".equalsIgnoreCase(status)) {
                    queryWrapper.eq(Notification::getIsRead, true);
                } else {
                    return PageResult.of(List.of(), 0L, safePage, safePageSize);
                }
            }

            if (priority != null && !priority.isBlank()) {
                if (!"MEDIUM".equalsIgnoreCase(priority)) {
                    return PageResult.of(List.of(), 0L, safePage, safePageSize);
                }
            }

            queryWrapper.orderByDesc(Notification::getCreateTime);
            notificationMapper.selectPage(notificationPage, queryWrapper);

            List<Map<String, Object>> list = notificationPage.getRecords().stream()
                    .map(this::toNotificationItem)
                    .map(this::stripInternalFields)
                    .collect(Collectors.toList());
            return PageResult.of(list, notificationPage.getTotal(), safePage, safePageSize);

        } else if ("APPROVAL".equalsIgnoreCase(type)) {
            if (status != null && !status.isBlank() && !"PENDING".equalsIgnoreCase(status)) {
                return PageResult.of(List.of(), 0L, safePage, safePageSize);
            }

            Integer priorityInt = null;
            if (priority != null && !priority.isBlank()) {
                if ("LOW".equalsIgnoreCase(priority)) priorityInt = 1;
                else if ("MEDIUM".equalsIgnoreCase(priority)) priorityInt = 2;
                else if ("HIGH".equalsIgnoreCase(priority)) priorityInt = 3;
                else if ("CRITICAL".equalsIgnoreCase(priority)) priorityInt = 4;
                else return PageResult.of(List.of(), 0L, safePage, safePageSize);
            }

            PageResult<ChangeRequest> changeRequestPage = changeRequestService.listChangeRequests(
                    null, safePage, safePageSize, "UNDER_REVIEW", priorityInt, null, null, null, userId, null, null
            );

            List<Map<String, Object>> list = changeRequestPage.getList().stream()
                    .map(this::toApprovalInboxItem)
                    .map(this::stripInternalFields)
                    .collect(Collectors.toList());
            return PageResult.of(list, changeRequestPage.getTotal(), safePage, safePageSize);
        }

        // type == null case (consolidated list with limited scanning for scalability)
        List<Map<String, Object>> items = new ArrayList<>();
        
        // 1. Load up to safePageSize tasks
        LambdaQueryWrapper<Task> taskWrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .eq(Task::getDeleted, false);
        if (status != null && !status.isBlank()) {
            if ("PENDING".equalsIgnoreCase(status)) {
                taskWrapper.and(q -> q.eq(Task::getStatus, 0).or().eq(Task::getStatus, 5).or().isNull(Task::getStatus));
            } else if ("PROCESSING".equalsIgnoreCase(status)) {
                taskWrapper.and(q -> q.eq(Task::getStatus, 1).or().eq(Task::getStatus, 2));
            } else if ("DONE".equalsIgnoreCase(status)) {
                taskWrapper.eq(Task::getStatus, 3);
            } else if ("ARCHIVED".equalsIgnoreCase(status)) {
                taskWrapper.eq(Task::getStatus, 4);
            }
        }
        if (priority != null && !priority.isBlank()) {
            if ("LOW".equalsIgnoreCase(priority)) taskWrapper.eq(Task::getPriority, 1);
            else if ("MEDIUM".equalsIgnoreCase(priority)) taskWrapper.eq(Task::getPriority, 2);
            else if ("HIGH".equalsIgnoreCase(priority)) taskWrapper.eq(Task::getPriority, 3);
            else if ("CRITICAL".equalsIgnoreCase(priority)) taskWrapper.eq(Task::getPriority, 4);
        }
        taskWrapper.orderByDesc(Task::getCreateTime).last("LIMIT " + safePageSize);
        items.addAll(taskMapper.selectList(taskWrapper).stream().map(this::toTaskItem).collect(Collectors.toList()));

        // 2. Load up to safePageSize notifications
        LambdaQueryWrapper<Notification> notifyWrapper = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getDeleted, false);
        if (status != null && !status.isBlank()) {
            if ("PENDING".equalsIgnoreCase(status)) {
                notifyWrapper.eq(Notification::getIsRead, false);
            } else if ("DONE".equalsIgnoreCase(status)) {
                notifyWrapper.eq(Notification::getIsRead, true);
            }
        }
        if (priority != null && !priority.isBlank()) {
            if (!"MEDIUM".equalsIgnoreCase(priority)) {
                notifyWrapper.eq(Notification::getId, -1L); // force empty if priority isn't MEDIUM
            }
        }
        notifyWrapper.orderByDesc(Notification::getCreateTime).last("LIMIT " + safePageSize);
        items.addAll(notificationMapper.selectList(notifyWrapper).stream().map(this::toNotificationItem).collect(Collectors.toList()));

        // 3. Load up to safePageSize approvals
        if (status == null || "PENDING".equalsIgnoreCase(status)) {
            Integer priorityInt = null;
            if (priority != null && !priority.isBlank()) {
                if ("LOW".equalsIgnoreCase(priority)) priorityInt = 1;
                else if ("MEDIUM".equalsIgnoreCase(priority)) priorityInt = 2;
                else if ("HIGH".equalsIgnoreCase(priority)) priorityInt = 3;
                else if ("CRITICAL".equalsIgnoreCase(priority)) priorityInt = 4;
            }
            PageResult<ChangeRequest> changeRequestPage = changeRequestService.listChangeRequests(
                    null, 1, safePageSize, "UNDER_REVIEW", priorityInt, null, null, null, userId, null, null
            );
            items.addAll(changeRequestPage.getList().stream().map(this::toApprovalInboxItem).collect(Collectors.toList()));
        }

        List<Map<String, Object>> filtered = items.stream()
                .sorted(Comparator.comparing((Map<String, Object> item) -> (LocalDateTime) item.get("_sortTime"), Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        int total = filtered.size();
        int from = Math.min((safePage - 1) * safePageSize, total);
        int to = Math.min(from + safePageSize, total);
        List<Map<String, Object>> pageList = filtered.subList(from, to).stream()
                .map(this::stripInternalFields)
                .collect(Collectors.toList());

        return PageResult.of(pageList, (long) total, safePage, safePageSize);
    }

    @Override
    public Map<String, Object> getInboxItemDetail(Long userId, Long itemId) {
        Notification notification = notificationMapper.selectOne(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getId, itemId)
                .eq(Notification::getUserId, userId)
                .eq(Notification::getDeleted, false));
        if (notification != null) {
            return stripInternalFields(toNotificationItem(notification));
        }

        Task task = taskMapper.selectOne(new LambdaQueryWrapper<Task>()
                .eq(Task::getId, itemId)
                .eq(Task::getAssigneeId, userId)
                .eq(Task::getDeleted, false));
        if (task != null) {
            return stripInternalFields(toTaskItem(task));
        }

        ChangeRequest approval = changeRequestMapper.selectOne(new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getId, itemId)
                .eq(ChangeRequest::getReviewerId, userId)
                .eq(ChangeRequest::getDeleted, false));
        if (approval != null) {
            return stripInternalFields(toApprovalInboxItem(approval));
        }

        throw new BusinessException(ResultCode.NOT_FOUND, "收件箱条目不存在");
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value = "inbox-list", allEntries = true)
    public BatchActionResult batchMarkRead(Long userId, List<Long> itemIds) {
        List<Long> ids = normalizeIds(itemIds);
        if (ids.isEmpty()) {
            return new BatchActionResult(true, 0);
        }

        int affected = notificationMapper.markAsReadBatch(ids, userId);
        return new BatchActionResult(true, affected);
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value = "inbox-list", allEntries = true)
    public BatchActionResult batchClaim(Long userId, List<Long> itemIds) {
        List<Long> ids = normalizeIds(itemIds);
        if (ids.isEmpty()) {
            return new BatchActionResult(true, 0);
        }

        int affected = 0;
        affected += notificationMapper.markAsReadBatch(ids, userId);

        for (Long id : ids) {
            Task task = taskMapper.selectOne(new LambdaQueryWrapper<Task>()
                    .eq(Task::getId, id)
                    .eq(Task::getAssigneeId, userId)
                    .eq(Task::getDeleted, false));
            if (task != null) {
                if (task.getStatus() == null || task.getStatus() == 0 || task.getStatus() == 5) {
                    task.setStatus(1);
                    task.setUpdateTime(LocalDateTime.now());
                    taskMapper.updateById(task);
                }
                affected++;
            }
        }
        return new BatchActionResult(true, affected);
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value = "inbox-list", allEntries = true)
    public BatchActionResult batchArchive(Long userId, List<Long> itemIds) {
        List<Long> ids = normalizeIds(itemIds);
        if (ids.isEmpty()) {
            return new BatchActionResult(true, 0);
        }

        int affected = notificationMapper.deleteNotificationBatch(ids, userId);
        for (Long id : ids) {
            Task task = taskMapper.selectOne(new LambdaQueryWrapper<Task>()
                    .eq(Task::getId, id)
                    .eq(Task::getAssigneeId, userId)
                    .eq(Task::getDeleted, false));
            if (task != null) {
                task.setStatus(4);
                task.setUpdateTime(LocalDateTime.now());
                taskMapper.updateById(task);
                affected++;
            }
        }
        return new BatchActionResult(true, affected);
    }

    @Override
    public PageResult<Map<String, Object>> listApprovals(Long userId,
                                                          Integer page,
                                                          Integer pageSize,
                                                          String riskLevel) {
        int safePage = page == null || page < 1 ? 1 : page;
        int safePageSize = pageSize == null || pageSize < 1 ? 20 : pageSize;

        PageResult<ChangeRequest> changeRequestPage = changeRequestService
                .listPendingApprovalChangeRequests(userId, safePage, safePageSize);

        List<Map<String, Object>> list = changeRequestPage.getList().stream()
                .filter(item -> riskLevel == null || riskLevel.isBlank() || riskLevel.equalsIgnoreCase(priorityToRiskLevel(item.getPriority())))
                .map(this::toApprovalItem)
                .collect(Collectors.toList());

        Long total = riskLevel == null || riskLevel.isBlank()
                ? changeRequestPage.getTotal()
                : (long) list.size();

        return PageResult.of(list, total, safePage, safePageSize);
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value = "inbox-list", allEntries = true)
    public boolean approve(Long userId, Long approvalId, String comment) {
        changeRequestService.approveChangeRequest(approvalId, "APPROVED", comment, userId);
        return true;
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value = "inbox-list", allEntries = true)
    public boolean reject(Long userId, Long approvalId, String comment) {
        changeRequestService.approveChangeRequest(approvalId, "REJECTED", comment, userId);
        return true;
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value = "inbox-list", allEntries = true)
    public boolean reassign(Long userId, Long approvalId, Long targetAssigneeId, String comment) {
        if (targetAssigneeId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "targetAssigneeId 不能为空");
        }

        ChangeRequest changeRequest = changeRequestMapper.selectById(approvalId);
        if (changeRequest == null || changeRequest.getDeleted()) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "审批记录不存在");
        }
        if (!Objects.equals(changeRequest.getReviewerId(), userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅当前审批人可转交");
        }

        changeRequest.setReviewerId(targetAssigneeId);
        changeRequest.setUpdaterId(userId);
        changeRequest.setUpdateTime(LocalDateTime.now());
        changeRequestMapper.updateById(changeRequest);
        return true;
    }

    private List<Map<String, Object>> loadTaskItems(Long userId) {
        List<Task> tasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .eq(Task::getDeleted, false)
                .orderByDesc(Task::getCreateTime)
                .last("LIMIT " + MAX_SCAN_SIZE));
        return tasks.stream().map(this::toTaskItem).collect(Collectors.toList());
    }

    private List<Map<String, Object>> loadNotificationItems(Long userId) {
        List<Notification> notifications = notificationMapper.findByUserId(userId).stream()
                .limit(MAX_SCAN_SIZE)
                .collect(Collectors.toList());
        return notifications.stream().map(this::toNotificationItem).collect(Collectors.toList());
    }

    private List<Map<String, Object>> loadApprovalItems(Long userId) {
        PageResult<ChangeRequest> pending = changeRequestService.listPendingApprovalChangeRequests(userId, 1, MAX_SCAN_SIZE);
        return pending.getList().stream().map(this::toApprovalInboxItem).collect(Collectors.toList());
    }

    private Map<String, Object> toTaskItem(Task task) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", task.getId());
        item.put("type", "TASK");
        item.put("title", task.getTitle());
        item.put("status", taskStatus(task.getStatus()));
        item.put("priority", priorityToRiskLevel(task.getPriority()));
        item.put("dueAt", task.getDueDate() == null ? null : task.getDueDate().toString());
        item.put("entityType", "TASK");
        item.put("entityId", String.valueOf(task.getId()));
        item.put("entityUrl", "/tasks/" + task.getId());
        item.put("traceId", "TASK-" + task.getId());
        item.put("createdAt", toIso(task.getCreateTime()));
        item.put("_sortTime", task.getCreateTime());
        return item;
    }

    private Map<String, Object> toNotificationItem(Notification notification) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", notification.getId());
        item.put("type", "NOTIFICATION");
        item.put("title", notification.getTitle());
        item.put("status", Boolean.TRUE.equals(notification.getIsRead()) ? "DONE" : "PENDING");
        item.put("priority", "MEDIUM");
        item.put("dueAt", null);
        item.put("entityType", notification.getRelatedType() == null ? "NOTIFICATION" : notification.getRelatedType());
        item.put("entityId", notification.getRelatedId() == null ? String.valueOf(notification.getId()) : String.valueOf(notification.getRelatedId()));
        item.put("entityUrl", "/notifications/" + notification.getId());
        item.put("traceId", "NOTIFY-" + notification.getId());
        item.put("createdAt", toIso(notification.getCreateTime()));
        item.put("_sortTime", notification.getCreateTime());
        return item;
    }

    private Map<String, Object> toApprovalInboxItem(ChangeRequest changeRequest) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", changeRequest.getId());
        item.put("type", "APPROVAL");
        item.put("title", changeRequest.getTitle());
        item.put("status", "PENDING");
        item.put("priority", priorityToRiskLevel(changeRequest.getPriority()));
        item.put("dueAt", null);
        item.put("entityType", "CHANGE");
        item.put("entityId", String.valueOf(changeRequest.getId()));
        item.put("entityUrl", "/change-requests/" + changeRequest.getId());
        item.put("traceId", "CR-" + changeRequest.getId());
        item.put("createdAt", toIso(changeRequest.getCreateTime()));
        item.put("_sortTime", changeRequest.getCreateTime());
        return item;
    }

    private Map<String, Object> toApprovalItem(ChangeRequest changeRequest) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", changeRequest.getId());
        item.put("title", changeRequest.getTitle());
        item.put("riskLevel", priorityToRiskLevel(changeRequest.getPriority()));
        item.put("sourceType", "CHANGE_REQUEST");
        item.put("sourceId", String.valueOf(changeRequest.getId()));
        item.put("assigneeName", resolveUserName(changeRequest.getReviewerId()));
        item.put("createdAt", toIso(changeRequest.getCreateTime()));
        return item;
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return null;
        }
        com.promanage.common.entity.User user = userService.getById(userId);
        return user == null ? null : (user.getRealName() == null ? user.getUsername() : user.getRealName());
    }

    private List<Long> normalizeIds(List<Long> itemIds) {
        if (itemIds == null) {
            return List.of();
        }
        return itemIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
    }

    private boolean matchesFilter(Object value, String filter) {
        if (filter == null || filter.isBlank()) {
            return true;
        }
        return filter.equalsIgnoreCase(String.valueOf(value));
    }

    private String taskStatus(Integer status) {
        if (status == null) {
            return "PENDING";
        }
        switch (status) {
            case 0:
                return "PENDING";
            case 1:
            case 2:
                return "PROCESSING";
            case 3:
                return "DONE";
            case 4:
                return "ARCHIVED";
            case 5:
                return "PENDING";
            default:
                return "PENDING";
        }
    }

    private String priorityToRiskLevel(Integer priority) {
        if (priority == null) {
            return "MEDIUM";
        }
        switch (priority) {
            case 1:
                return "LOW";
            case 2:
                return "MEDIUM";
            case 3:
                return "HIGH";
            case 4:
                return "CRITICAL";
            default:
                return "MEDIUM";
        }
    }

    private String toIso(LocalDateTime time) {
        return time == null ? null : time.toString();
    }

    private Map<String, Object> stripInternalFields(Map<String, Object> item) {
        Map<String, Object> copy = new LinkedHashMap<>(item);
        copy.remove("_sortTime");
        return copy;
    }
}
