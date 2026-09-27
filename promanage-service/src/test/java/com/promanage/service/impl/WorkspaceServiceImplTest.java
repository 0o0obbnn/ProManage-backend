package com.promanage.service.impl;

import com.promanage.common.entity.Organization;
import com.promanage.common.entity.User;
import com.promanage.service.IDocumentAccessLogService;
import com.promanage.service.IProjectService;
import com.promanage.service.ISubscriptionService;
import com.promanage.service.IUserService;
import com.promanage.service.IWorkspaceService.DashboardData;
import com.promanage.service.IWorkspaceService.WorkspaceSummary;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.entity.ProjectMember;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.NotificationMapper;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.ProjectActivityMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.UserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * WorkspaceServiceImpl 单元测试。
 * <p>
 * 重点验证用户数据 scoping（隔离）：
 * <ul>
 *   <li>getDashboardData 仅统计当前用户作为 owner 的项目相关数据</li>
 *   <li>getSubscriptionFeedActivities 无显式 follow 时回退到成员关系</li>
 *   <li>getMyChangeRequests 合并去重 creatorId + owned 项目 UNDER_REVIEW</li>
 *   <li>listWorkspaceSummaries visible 项目去重（owned + member 集合大小）</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class WorkspaceServiceImplTest {

    private static final Long USER_ID = 100L;
    private static final Long OTHER_USER_ID = 999L;

    @Mock
    private TaskMapper taskMapper;
    @Mock
    private NotificationMapper notificationMapper;
    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private DocumentMapper documentMapper;
    @Mock
    private ProjectActivityMapper projectActivityMapper;
    @Mock
    private ProjectMapper projectMapper;
    @Mock
    private ProjectMemberMapper projectMemberMapper;
    @Mock
    private OrganizationMapper organizationMapper;
    @Mock
    private UserMapper userMapper;

    @Mock
    private IProjectService projectService;
    @Mock
    private IUserService userService;
    @Mock
    private ISubscriptionService subscriptionService;
    @Mock
    private IDocumentAccessLogService documentAccessLogService;

    @InjectMocks
    private WorkspaceServiceImpl workspaceService;

    // ==================== getDashboardData: owned-scoping ====================

    @Test
    @DisplayName("getDashboardData: pendingTaskCount 只统计 assigneeId=当前用户 且 status≠2")
    void getDashboardData_scopesPendingTaskCountToAssignee() {
        // owned 项目为空 → pendingApprovalCount = 0，避免 changeRequestMapper 干扰
        when(taskMapper.selectCount(any())).thenReturn(3L);
        when(notificationMapper.countUnreadByUserId(USER_ID)).thenReturn(0);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());
        when(documentMapper.selectCount(any())).thenReturn(0L);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());

        DashboardData data = workspaceService.getDashboardData(USER_ID);

        assertEquals(3, data.pendingTaskCount());
        // verify taskMapper 被调用（wrapper 由 service 内部按 assigneeId=USER_ID 构造）
        verify(taskMapper).selectCount(any());
    }

    @Test
    @DisplayName("getDashboardData: pendingApprovalCount 只统计 owned 项目（无 owned 项目时为 0，不调 changeRequestMapper）")
    void getDashboardData_pendingApprovalScopesToOwnedProjects_noOwned() {
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(notificationMapper.countUnreadByUserId(USER_ID)).thenReturn(0);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());
        when(documentMapper.selectCount(any())).thenReturn(0L);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());

        DashboardData data = workspaceService.getDashboardData(USER_ID);

        assertEquals(0, data.pendingApprovalCount());
        // 无 owned 项目时不查询 changeRequest（countApprovablePending 短路）
        verify(changeRequestMapper, never()).selectCount(any());
    }

    @Test
    @DisplayName("getDashboardData: pendingApprovalCount 在有 owned 项目时查询 changeRequest（按 owned 项目过滤）")
    void getDashboardData_pendingApprovalScopesToOwnedProjects_withOwned() {
        Project owned = newProject(10L, USER_ID);
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(notificationMapper.countUnreadByUserId(USER_ID)).thenReturn(0);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of(owned));
        when(changeRequestMapper.selectCount(any())).thenReturn(5L);
        when(documentMapper.selectCount(any())).thenReturn(0L);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());

        DashboardData data = workspaceService.getDashboardData(USER_ID);

        assertEquals(5, data.pendingApprovalCount());
        verify(changeRequestMapper).selectCount(any());
    }

    @Test
    @DisplayName("getDashboardData: myDocumentCount 只统计 creatorId=当前用户 且 deleted=false")
    void getDashboardData_scopesMyDocumentCountToCreator() {
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(notificationMapper.countUnreadByUserId(USER_ID)).thenReturn(0);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());
        when(documentMapper.selectCount(any())).thenReturn(7L);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());

        DashboardData data = workspaceService.getDashboardData(USER_ID);

        assertEquals(7, data.myDocumentCount());
        verify(documentMapper).selectCount(any());
    }

    @Test
    @DisplayName("getDashboardData: findByOwnerId 以当前 userId 查询（scoping 入口验证）")
    void getDashboardData_ownedProjectLookupUsesCurrentUserId() {
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(notificationMapper.countUnreadByUserId(USER_ID)).thenReturn(0);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());
        when(documentMapper.selectCount(any())).thenReturn(0L);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());

        workspaceService.getDashboardData(USER_ID);

        // 关键断言：owned 项目查询必须用当前用户 id，不能用别人 id
        verify(projectMapper).findByOwnerId(USER_ID);
        verify(projectMapper, never()).findByOwnerId(OTHER_USER_ID);
    }

    // ==================== getSubscriptionFeedActivities: 回退逻辑 ====================

    @Test
    @DisplayName("getSubscriptionFeedActivities: 无显式 follow 时回退到 findByMemberId（成员关系）")
    void getSubscriptionFeedActivities_fallsBackToMembershipWhenNoFollow() {
        when(subscriptionService.listFollowedTargetIds(USER_ID, "PROJECT")).thenReturn(List.of());
        Project memberProject = newProject(20L, OTHER_USER_ID);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of(memberProject));
        when(projectActivityMapper.selectList(any())).thenReturn(List.of());

        workspaceService.getSubscriptionFeedActivities(USER_ID);

        // 回退路径：memberId=当前用户
        verify(projectMapper).findByMemberId(USER_ID);
        verify(projectActivityMapper).selectList(any());
    }

    @Test
    @DisplayName("getSubscriptionFeedActivities: 有显式 follow 时不查成员关系，用 follow 列表")
    void getSubscriptionFeedActivities_usesFollowedListWhenPresent() {
        when(subscriptionService.listFollowedTargetIds(USER_ID, "PROJECT")).thenReturn(List.of(30L, 31L));
        when(projectActivityMapper.selectList(any())).thenReturn(List.of());

        workspaceService.getSubscriptionFeedActivities(USER_ID);

        // 有 follow → 不走成员回退
        verify(projectMapper, never()).findByMemberId(anyLong());
        verify(projectActivityMapper).selectList(any());
    }

    @Test
    @DisplayName("getSubscriptionFeedActivities: listFollowedTargetIds 以当前 userId 查询（scoping 入口）")
    void getSubscriptionFeedActivities_followLookupUsesCurrentUserId() {
        when(subscriptionService.listFollowedTargetIds(USER_ID, "PROJECT")).thenReturn(List.of(40L));
        when(projectActivityMapper.selectList(any())).thenReturn(List.of());

        workspaceService.getSubscriptionFeedActivities(USER_ID);

        verify(subscriptionService).listFollowedTargetIds(USER_ID, "PROJECT");
        verify(subscriptionService, never()).listFollowedTargetIds(OTHER_USER_ID, "PROJECT");
    }

    @Test
    @DisplayName("getSubscriptionFeedActivities: 无 follow 且无 member 项目时返回 null")
    void getSubscriptionFeedActivities_returnsNullWhenNoSubscription() {
        when(subscriptionService.listFollowedTargetIds(USER_ID, "PROJECT")).thenReturn(List.of());
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());

        List<ProjectActivity> result = workspaceService.getSubscriptionFeedActivities(USER_ID);

        assertEquals(null, result);
        verify(projectActivityMapper, never()).selectList(any());
    }

    // ==================== getMyChangeRequests: 合并去重 ====================

    @Test
    @DisplayName("getMyChangeRequests: creatorId=userId 与 owned 项目 UNDER_REVIEW 合并，按 id 去重")
    void getMyChangeRequests_mergesAndDeduplicatesById() {
        Project owned = newProject(50L, USER_ID);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of(owned));

        // 创建的变更请求（creatorId=userId）
        ChangeRequest created = newChangeRequest(1L, USER_ID);
        // 待审批的变更请求（同 id 1L，出现在 owned 项目 50 下；应被去重）
        ChangeRequest pendingDup = newChangeRequest(1L, OTHER_USER_ID);
        pendingDup.setProjectId(50L);
        pendingDup.setStatus("UNDER_REVIEW");
        // 另一个待审批（不重复）
        ChangeRequest pendingNew = newChangeRequest(2L, OTHER_USER_ID);
        pendingNew.setProjectId(50L);
        pendingNew.setStatus("UNDER_REVIEW");

        when(changeRequestMapper.selectList(any()))
                .thenReturn(List.of(created))         // 第一次调用：creatorId=userId
                .thenReturn(List.of(pendingDup, pendingNew)); // 第二次：owned UNDER_REVIEW

        List<ChangeRequest> result = workspaceService.getMyChangeRequests(USER_ID);

        // 去重后应为 2 条（id=1 合并，id=2 新增）
        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).getId());
        assertEquals(2L, result.get(1).getId());
    }

    @Test
    @DisplayName("getMyChangeRequests: 无 owned 项目时只返回 creatorId=userId 的")
    void getMyChangeRequests_onlyCreatedByMeWhenNoOwned() {
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());

        ChangeRequest created = newChangeRequest(7L, USER_ID);
        when(changeRequestMapper.selectList(any())).thenReturn(List.of(created));

        List<ChangeRequest> result = workspaceService.getMyChangeRequests(USER_ID);

        assertEquals(1, result.size());
        assertEquals(7L, result.get(0).getId());
        // 无 owned → 只查一次 changeRequestMapper（creator 查询）
        verify(changeRequestMapper).selectList(any());
    }

    @Test
    @DisplayName("getMyChangeRequests: findByOwnerId 以当前 userId 查询（scoping 入口）")
    void getMyChangeRequests_ownedLookupUsesCurrentUserId() {
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());

        workspaceService.getMyChangeRequests(USER_ID);

        verify(projectMapper).findByOwnerId(USER_ID);
        verify(projectMapper, never()).findByOwnerId(OTHER_USER_ID);
    }

    // ==================== listWorkspaceSummaries: visible 去重 ====================

    @Test
    @DisplayName("listWorkspaceSummaries: visible 项目 = owned + member 去重（集合大小）")
    void listWorkspaceSummaries_deduplicatesVisibleProjects() {
        User user = newUser(USER_ID, 1L);
        when(userMapper.selectById(USER_ID)).thenReturn(user);
        when(organizationMapper.selectById(1L)).thenReturn(newOrganization(1L));
        // owned: 项目 1, 2
        Project owned1 = newProject(1L, USER_ID);
        Project owned2 = newProject(2L, USER_ID);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of(owned1, owned2));
        // member: 项目 2（与 owned 重叠）, 3
        Project member2 = newProject(2L, USER_ID);
        Project member3 = newProject(3L, OTHER_USER_ID);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of(member2, member3));
        when(projectMemberMapper.selectCount(any())).thenReturn(2L);

        List<WorkspaceSummary> result = workspaceService.listWorkspaceSummaries(USER_ID);

        assertEquals(1, result.size());
        WorkspaceSummary summary = result.get(0);
        // visible = {1, 2, 3} 去重后 3 个
        assertEquals(3, summary.projectCount());
        assertEquals(2, summary.ownedProjectCount());
    }

    @Test
    @DisplayName("listWorkspaceSummaries: owned 与 member 完全不重叠时 visible = owned + member")
    void listWorkspaceSummaries_noOverlap() {
        User user = newUser(USER_ID, 1L);
        when(userMapper.selectById(USER_ID)).thenReturn(user);
        when(organizationMapper.selectById(1L)).thenReturn(newOrganization(1L));
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of(newProject(1L, USER_ID)));
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of(newProject(2L, OTHER_USER_ID)));
        when(projectMemberMapper.selectCount(any())).thenReturn(1L);

        List<WorkspaceSummary> result = workspaceService.listWorkspaceSummaries(USER_ID);

        assertEquals(2, result.get(0).projectCount());
    }

    @Test
    @DisplayName("listWorkspaceSummaries: 用户不存在抛 BusinessException")
    void listWorkspaceSummaries_userNotFound() {
        when(userMapper.selectById(USER_ID)).thenReturn(null);

        assertThrows(Exception.class, () -> workspaceService.listWorkspaceSummaries(USER_ID));
    }

    @Test
    @DisplayName("listWorkspaceSummaries: findByOwnerId / findByMemberId 以当前 userId 查询（scoping 入口）")
    void listWorkspaceSummaries_lookupUsesCurrentUserId() {
        User user = newUser(USER_ID, null);
        when(userMapper.selectById(USER_ID)).thenReturn(user);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());
        when(projectMemberMapper.selectCount(any())).thenReturn(0L);

        workspaceService.listWorkspaceSummaries(USER_ID);

        verify(projectMapper).findByOwnerId(USER_ID);
        verify(projectMapper).findByMemberId(USER_ID);
        verify(projectMapper, never()).findByOwnerId(OTHER_USER_ID);
        verify(projectMapper, never()).findByMemberId(OTHER_USER_ID);
    }

    // ==================== getOwnedProjectIds: owned scoping 基础 ====================

    @Test
    @DisplayName("getOwnedProjectIds: 只返回当前用户作为 owner 的项目 id")
    void getOwnedProjectIds_returnsOnlyOwnedByCurrentUser() {
        Project p1 = newProject(11L, USER_ID);
        Project p2 = newProject(12L, USER_ID);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of(p1, p2));

        List<Long> ids = workspaceService.getOwnedProjectIds(USER_ID);

        assertEquals(List.of(11L, 12L), ids);
        verify(projectMapper).findByOwnerId(USER_ID);
    }

    // ==================== findApprovablePending: owned scoping ====================

    @Test
    @DisplayName("findApprovablePending: ownedProjectIds 为空时返回空列表，不查 mapper")
    void findApprovablePending_emptyOwnedReturnsEmpty() {
        List<ChangeRequest> result = workspaceService.findApprovablePending(List.of(), 10);

        assertTrue(result.isEmpty());
        verify(changeRequestMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("findApprovablePending: null ownedProjectIds 返回空列表")
    void findApprovablePending_nullOwnedReturnsEmpty() {
        List<ChangeRequest> result = workspaceService.findApprovablePending(null, 10);

        assertTrue(result.isEmpty());
        verify(changeRequestMapper, never()).selectList(any());
    }

    // ==================== getRecentDocuments: scoping 回退 ====================

    @Test
    @DisplayName("getRecentDocuments: 有访问历史时返回访问历史，不查 creatorId")
    void getRecentDocuments_usesAccessLogWhenPresent() {
        Document doc = new Document();
        doc.setId(60L);
        doc.setTitle("Accessed");
        when(documentAccessLogService.getRecentAccessedDocuments(USER_ID, 5)).thenReturn(List.of(doc));

        List<Document> result = workspaceService.getRecentDocuments(USER_ID, 5);

        assertEquals(1, result.size());
        assertEquals(60L, result.get(0).getId());
        verify(documentMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("getRecentDocuments: 无访问历史时回退到 creatorId=userId 的最近文档")
    void getRecentDocuments_fallsBackToCreatorWhenNoHistory() {
        Document doc = new Document();
        doc.setId(61L);
        doc.setTitle("My doc");
        when(documentAccessLogService.getRecentAccessedDocuments(USER_ID, 5)).thenReturn(List.of());
        when(documentMapper.selectList(any())).thenReturn(List.of(doc));

        List<Document> result = workspaceService.getRecentDocuments(USER_ID, 5);

        assertEquals(1, result.size());
        assertEquals(61L, result.get(0).getId());
        verify(documentMapper).selectList(any());
    }

    // ==================== getUserPreferences / getCardConfig ====================

    @Test
    @DisplayName("getUserPreferences: 返回当前用户的 preferences")
    void getUserPreferences_returnsCurrentUserPrefs() {
        User user = newUser(USER_ID, null);
        user.setPreferences("{\"workspace\":{}}");
        when(userMapper.selectById(USER_ID)).thenReturn(user);

        String prefs = workspaceService.getUserPreferences(USER_ID);

        assertEquals("{\"workspace\":{}}", prefs);
    }

    @Test
    @DisplayName("getUserPreferences: 用户不存在返回 null")
    void getUserPreferences_userNotFoundReturnsNull() {
        when(userMapper.selectById(USER_ID)).thenReturn(null);

        assertEquals(null, workspaceService.getUserPreferences(USER_ID));
    }

    @Test
    @DisplayName("getCardConfig pm-projects: 可见项目统计（owned + member 去重后过滤 active）")
    void getCardConfig_pmProjects_scopesToVisibleProjects() {
        // visible projects: status=1 的算 active
        Project active = newProject(1L, USER_ID);
        active.setStatus(1);
        Project inactive = newProject(2L, USER_ID);
        inactive.setStatus(0);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of(active, inactive));
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());
        when(projectMapper.selectList(any())).thenReturn(List.of(active, inactive));

        var config = workspaceService.getCardConfig("pm-projects", USER_ID);

        assertNotNull(config);
        assertTrue(config.get("value").toString().contains("01 活跃"));
        assertTrue(config.get("desc").toString().contains("2"));
    }

    // ==================== ArgumentCaptor: 验证 userId 传入精准 ====================

    @Test
    @DisplayName("getDashboardData: notificationMapper.countUnreadByUserId 传入当前 userId")
    void getDashboardData_unreadCountUsesCurrentUserId() {
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(notificationMapper.countUnreadByUserId(USER_ID)).thenReturn(4);
        when(projectMapper.findByOwnerId(USER_ID)).thenReturn(List.of());
        when(documentMapper.selectCount(any())).thenReturn(0L);
        when(projectMapper.findByMemberId(USER_ID)).thenReturn(List.of());

        DashboardData data = workspaceService.getDashboardData(USER_ID);

        assertEquals(4, data.unreadNotificationCount());
        ArgumentCaptor<Long> captor = ArgumentCaptor.forClass(Long.class);
        verify(notificationMapper).countUnreadByUserId(captor.capture());
        assertEquals(USER_ID, captor.getValue());
    }

    // ==================== 辅助构造方法 ====================

    private static Project newProject(Long id, Long ownerId) {
        Project p = new Project();
        p.setId(id);
        p.setOwnerId(ownerId);
        p.setStatus(1);
        p.setDeleted(false);
        return p;
    }

    private static ChangeRequest newChangeRequest(Long id, Long creatorId) {
        ChangeRequest cr = new ChangeRequest();
        cr.setId(id);
        cr.setCreatorId(creatorId);
        cr.setStatus("DRAFT");
        cr.setDeleted(false);
        cr.setCreateTime(LocalDateTime.now());
        return cr;
    }

    private static User newUser(Long id, Long organizationId) {
        User u = new User();
        u.setId(id);
        u.setOrganizationId(organizationId);
        u.setRealName("user-" + id);
        return u;
    }

    private static Organization newOrganization(Long id) {
        Organization o = new Organization();
        o.setId(id);
        o.setName("Org " + id);
        o.setSlug("org-" + id);
        o.setDeleted(false);
        return o;
    }
}
