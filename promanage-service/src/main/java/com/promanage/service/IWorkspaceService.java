package com.promanage.service;

import com.promanage.common.entity.Organization;
import com.promanage.common.entity.User;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.entity.Task;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 个人工作台聚合服务
 * <p>
 * 承重墙 §2.2：Controller 不得直接调用 Mapper，所有工作台相关数据访问均经由此 Service。
 * 该 Service 仅返回实体或简单聚合结构，HTTP 响应格式化（时间格式、ResponseDTO 组装）仍由 Controller 完成。
 */
public interface IWorkspaceService {

    /**
     * 工作空间列表：聚合当前用户的组织、可见项目、成员关系，返回原始聚合数据。
     * 返回单元素列表（保持与原 Controller 行为一致）。
     */
    List<WorkspaceSummary> listWorkspaceSummaries(Long userId);

    /**
     * 读取当前用户保存的卡片排序 JSON（tb_user.preferences），未保存时返回 null。
     */
    String getUserPreferences(Long userId);

    /**
     * 保存个性化卡片排序到用户 preferences 字段（写操作）。
     *
     * @return 若用户不存在返回 false；成功返回 true。
     */
    boolean saveCardOrder(Long userId, String role, List<String> cardIds);

    /**
     * 仪表盘聚合数据：待处理任务数、未读通知数、待审批数、订阅项目数、我的文档数。
     */
    DashboardData getDashboardData(Long userId);

    /**
     * 返回用户可审批的项目 ID（用户作为 owner 的项目）。
     */
    List<Long> getOwnedProjectIds(Long userId);

    /**
     * 待审批变更请求（按创建时间倒序，limit 条）。
     */
    List<ChangeRequest> findApprovablePending(List<Long> ownedProjectIds, int limit);

    /**
     * 待处理事项：分配给当前用户未完成任务（最多 10 条，按创建时间倒序）。
     */
    List<Task> getAssignedTasks(Long userId, int limit);

    /**
     * 待处理事项：当前用户未读通知（最多 limit 条）。
     */
    List<Notification> getUnreadNotifications(Long userId, int limit);

    /**
     * 活动流：当前用户通知（最多 limit 条，按自然顺序）。
     */
    List<Notification> getActivityStream(Long userId, int limit);

    /**
     * 我创建或待我审批的变更请求（去重合并）。
     */
    List<ChangeRequest> getMyChangeRequests(Long userId);

    /**
     * 订阅内容动态流：根据显式关注或项目成员关系，返回最近活动（最多 20 条）。
     * 返回 null 表示用户无任何订阅项目（Controller 应直接返回空列表）。
     */
    List<ProjectActivity> getSubscriptionFeedActivities(Long userId);

    /**
     * 批量解析项目名称（未知名回退为 "未知项目"）。
     */
    Map<Long, String> resolveProjectNames(List<Long> projectIds);

    /**
     * 批量解析用户真实姓名（未知名回退为 "未知用户"）。
     */
    Map<Long, String> resolveUserNames(List<Long> userIds);

    /**
     * 最近文档：按访问历史回退到本人最近更新文档。
     */
    List<Document> getRecentDocuments(Long userId, int limit);

    /**
     * 卡片配置（pm-projects / pm-health / pm-changes）原始数据，无匹配返回空 Map。
     */
    Map<String, Object> getCardConfig(String cardId, Long userId);

    // ==================== 内部聚合数据结构 ====================

    /**
     * 工作空间摘要原始数据（不含时间格式化）。
     */
    record WorkspaceSummary(
            Long id,
            String name,
            String code,
            String description,
            Long organizationId,
            int projectCount,
            int ownedProjectCount,
            long membershipCount,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        /**
         * 便捷构造：基于组织与用户信息构造，并自动计算 projectCount = owned + member（去重为集合大小）。
         */
        public static WorkspaceSummary of(final Organization organization, final Long userId,
                                          final int ownedProjectCount, final long membershipCount,
                                          final int visibleProjectCount,
                                          final LocalDateTime createdAt, final LocalDateTime updatedAt) {
            final Long orgId = organization == null ? null : organization.getId();
            final String name = (organization != null && organization.getName() != null)
                    ? organization.getName() : "个人工作空间";
            final String code = (organization != null && organization.getSlug() != null)
                    ? organization.getSlug() : "USER-" + userId;
            final String desc = organization != null ? organization.getDescription() : "当前用户个人工作空间";
            return new WorkspaceSummary(orgId != null ? orgId : userId, name, code, desc, orgId,
                    visibleProjectCount, ownedProjectCount, membershipCount, createdAt, updatedAt);
        }
    }

    /**
     * 仪表盘聚合原始计数。
     */
    record DashboardData(
            int pendingTaskCount,
            int unreadNotificationCount,
            int pendingApprovalCount,
            int subscribedProjectCount,
            int myDocumentCount
    ) {
    }
}
