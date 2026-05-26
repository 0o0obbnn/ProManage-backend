package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.dto.ChangeRequestTimelineResponse;
import com.promanage.service.dto.TimelineEvent;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestApproval;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Comment;
import com.promanage.service.mapper.ChangeRequestApprovalMapper;
import com.promanage.service.mapper.ChangeRequestImpactMapper;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.service.IUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChangeRequestTimelineBuilder {

    private final ChangeRequestApprovalMapper changeRequestApprovalMapper;
    private final ChangeRequestImpactMapper changeRequestImpactMapper;
    private final CommentMapper commentMapper;
    private final IUserService userService;

    public ChangeRequestTimelineResponse buildTimeline(ChangeRequest cr) {
        List<TimelineEvent> events = new ArrayList<>();

        addCreatedEvent(events, cr);
        addSubmittedEvent(events, cr);
        addApprovalEvents(events, cr);
        addApprovedStateEvent(events, cr);
        addImplementedEvent(events, cr);
        addClosedEvent(events, cr);
        addReopenedEvent(events, cr);
        addImpactAnalysisEvents(events, cr);
        addCommentEvents(events, cr);

        events.sort((a, b) -> {
            if (a.getTimestamp() == null && b.getTimestamp() == null) return 0;
            if (a.getTimestamp() == null) return 1;
            if (b.getTimestamp() == null) return -1;
            return a.getTimestamp().compareTo(b.getTimestamp());
        });

        log.info("构建变更请求时间线, changeRequestId={}, eventCount={}", cr.getId(), events.size());

        return ChangeRequestTimelineResponse.builder()
                .changeRequestId(cr.getId())
                .events(events)
                .build();
    }

    private void addCreatedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getCreateTime() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId())
                    .timestamp(cr.getCreateTime())
                    .eventType("CREATED")
                    .actorId(cr.getCreatorId())
                    .actorName(resolveUserName(cr.getCreatorId()))
                    .description("创建变更请求: " + cr.getTitle())
                    .build());
        }
    }

    private void addSubmittedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getSubmittedAt() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 100000)
                    .timestamp(cr.getSubmittedAt())
                    .eventType("SUBMITTED")
                    .actorId(cr.getRequesterId())
                    .actorName(resolveUserName(cr.getRequesterId()))
                    .description("提交变更请求审批")
                    .build());
        }
    }

    private void addApprovalEvents(List<TimelineEvent> events, ChangeRequest cr) {
        List<ChangeRequestApproval> approvals = changeRequestApprovalMapper.findByChangeRequestId(cr.getId());
        for (ChangeRequestApproval approval : approvals) {
            String eventType = "APPROVED".equals(approval.getStatus()) ? "APPROVED" : "REJECTED";
            LocalDateTime ts = approval.getApprovedAt() != null
                    ? approval.getApprovedAt()
                    : approval.getCreateTime();

            Map<String, Object> metadata = new HashMap<>();
            if (approval.getComments() != null) {
                metadata.put("comments", approval.getComments());
            }
            if (approval.getApprovalStep() != null) {
                metadata.put("approvalStep", approval.getApprovalStep());
            }
            if (approval.getApprovalLevel() != null) {
                metadata.put("approvalLevel", approval.getApprovalLevel());
            }

            String desc = "APPROVED".equals(eventType) ? "审批通过" : "审批拒绝";

            events.add(TimelineEvent.builder()
                    .id(approval.getId())
                    .timestamp(ts)
                    .eventType(eventType)
                    .actorId(approval.getApproverId())
                    .actorName(approval.getApproverName() != null
                            ? approval.getApproverName()
                            : resolveUserName(approval.getApproverId()))
                    .description(desc)
                    .metadata(metadata.isEmpty() ? null : metadata)
                    .build());
        }
    }

    private void addApprovedStateEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getApprovedAt() != null) {
            boolean hasApprovalRecord = events.stream()
                    .anyMatch(e -> "APPROVED".equals(e.getEventType())
                            && cr.getApprovedAt().equals(e.getTimestamp()));
            if (!hasApprovalRecord) {
                events.add(TimelineEvent.builder()
                        .id(cr.getId() + 200000)
                        .timestamp(cr.getApprovedAt())
                        .eventType("APPROVED")
                        .actorId(cr.getReviewerId())
                        .actorName(resolveUserName(cr.getReviewerId()))
                        .description("审批通过")
                        .build());
            }
        }
    }

    private void addImplementedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getImplementedAt() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 300000)
                    .timestamp(cr.getImplementedAt())
                    .eventType("IMPLEMENTED")
                    .actorId(cr.getAssigneeId())
                    .actorName(resolveUserName(cr.getAssigneeId()))
                    .description("变更已实施")
                    .build());
        }
    }

    private void addClosedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getClosedAt() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 400000)
                    .timestamp(cr.getClosedAt())
                    .eventType("CLOSED")
                    .actorId(cr.getUpdaterId())
                    .actorName(resolveUserName(cr.getUpdaterId()))
                    .description("关闭变更请求")
                    .build());
        }
    }

    private void addReopenedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if ("DRAFT".equals(cr.getStatus()) && cr.getSubmittedAt() != null && cr.getClosedAt() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 500000)
                    .timestamp(cr.getUpdateTime())
                    .eventType("REOPENED")
                    .actorId(cr.getUpdaterId())
                    .actorName(resolveUserName(cr.getUpdaterId()))
                    .description("重新打开变更请求")
                    .build());
        }
    }

    private void addImpactAnalysisEvents(List<TimelineEvent> events, ChangeRequest cr) {
        LambdaQueryWrapper<ChangeRequestImpact> wrapper = new LambdaQueryWrapper<ChangeRequestImpact>()
                .eq(ChangeRequestImpact::getChangeRequestId, cr.getId())
                .eq(ChangeRequestImpact::getDeleted, false)
                .orderByDesc(ChangeRequestImpact::getCreateTime);

        List<ChangeRequestImpact> impacts = changeRequestImpactMapper.selectList(wrapper).stream()
                .filter(impact -> !impact.getDeleted())
                .collect(Collectors.toList());

        for (ChangeRequestImpact impact : impacts) {
            Map<String, Object> metadata = new HashMap<>();
            if (impact.getEntityType() != null) {
                metadata.put("entityType", impact.getEntityType());
            }
            if (impact.getEntityTitle() != null) {
                metadata.put("entityTitle", impact.getEntityTitle());
            }
            if (impact.getImpactLevel() != null) {
                metadata.put("impactLevel", impact.getImpactLevel());
            }
            if (impact.getConfidenceScore() != null) {
                metadata.put("confidenceScore", impact.getConfidenceScore());
            }

            events.add(TimelineEvent.builder()
                    .id(impact.getId() + 600000)
                    .timestamp(impact.getCreateTime())
                    .eventType("IMPACT_ANALYSIS")
                    .actorId(impact.getCreatorId())
                    .actorName(resolveUserName(impact.getCreatorId()))
                    .description("执行影响分析，发现 " + impacts.size() + " 个受影响实体")
                    .metadata(metadata.isEmpty() ? null : metadata)
                    .build());
        }
    }

    private void addCommentEvents(List<TimelineEvent> events, ChangeRequest cr) {
        try {
            List<Comment> comments = commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", cr.getId());
            for (Comment comment : comments) {
                Map<String, Object> metadata = new HashMap<>();
                if (comment.getContent() != null) {
                    String content = comment.getContent();
                    metadata.put("contentPreview", content.length() > 100
                            ? content.substring(0, 100) + "..."
                            : content);
                }

                events.add(TimelineEvent.builder()
                        .id(comment.getId() + 700000)
                        .timestamp(comment.getCreateTime())
                        .eventType("COMMENT_ADDED")
                        .actorId(comment.getAuthorId())
                        .actorName(resolveUserName(comment.getAuthorId()))
                        .description("添加评论")
                        .metadata(metadata.isEmpty() ? null : metadata)
                        .build());
            }
        } catch (Exception e) {
            log.warn("查询变更请求评论事件失败, changeRequestId={}", cr.getId(), e);
        }
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            var user = userService.getById(userId);
            return user != null ? user.getRealName() : null;
        } catch (Exception e) {
            log.warn("查询用户名称失败, userId={}", userId);
            return null;
        }
    }
}
