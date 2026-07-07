package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.enums.BugStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.service.entity.Bug;
import com.promanage.service.entity.BugActivity;
import com.promanage.service.mapper.BugActivityMapper;
import com.promanage.service.mapper.BugMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BugServiceImpl 单元测试（B9：测试 FAIL 自动建 Bug + Bug CRUD + 状态机）。
 *
 * @author ProManage Team
 * @since M1-08
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BugServiceImpl 单元测试")
class BugServiceImplTest {

    private static final Long BUG_ID = 1L;
    private static final Long PROJECT_ID = 10L;
    private static final Long USER_ID = 100L;
    private static final Long TEST_CASE_ID = 500L;
    private static final Long EXECUTION_ID = 900L;

    @Mock
    private BugMapper bugMapper;

    @Mock
    private BugActivityMapper bugActivityMapper;

    @InjectMocks
    private BugServiceImpl bugService;

    // ==================== getBugById ====================

    @Test
    @DisplayName("getBugById: 存在时正常返回")
    void shouldGetBugById_whenBugExists() {
        Bug bug = openBug();
        when(bugMapper.selectById(BUG_ID)).thenReturn(bug);

        Bug result = bugService.getBugById(BUG_ID);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(BUG_ID);
        assertThat(result.getStatus()).isEqualTo(BugStatus.OPEN.getCode());
        verify(bugMapper).selectById(BUG_ID);
    }

    @Test
    @DisplayName("getBugById: 不存在时抛 DATA_NOT_FOUND")
    void shouldThrowNotFound_whenBugNotExists() {
        when(bugMapper.selectById(BUG_ID)).thenReturn(null);

        assertThatThrownBy(() -> bugService.getBugById(BUG_ID))
                .isInstanceOf(com.promanage.common.exception.BusinessException.class);
    }

    // ==================== listBugs ====================

    @Test
    @DisplayName("listBugs: 正常分页返回")
    void shouldListBugs_whenValidParamsProvided() {
        Bug bug = openBug();
        Page<Bug> page = new Page<>(1, 20);
        page.setRecords(Arrays.asList(bug));
        page.setTotal(1);
        when(bugMapper.selectPage(any(IPage.class), any())).thenReturn(page);

        PageResult<Bug> result = bugService.listBugs(PROJECT_ID, null, null, 1, 20);

        assertThat(result).isNotNull();
        assertThat(result.getTotal()).isEqualTo(1L);
        assertThat(result.getItems()).hasSize(1);
        verify(bugMapper).selectPage(any(IPage.class), any());
    }

    // ==================== createBugFromTestFailure (B9 核心) ====================

    @Test
    @DisplayName("createBugFromTestFailure: 应创建 OPEN 状态 Bug 并关联 testCaseId/testExecutionId")
    void shouldCreateBugFromTestFailure() {
        ArgumentCaptor<Bug> captor = ArgumentCaptor.forClass(Bug.class);
        when(bugMapper.insert(captor.capture())).thenAnswer(inv -> {
            ((Bug) inv.getArgument(0)).setId(BUG_ID);
            return 1;
        });

        String reason = "登录按钮点击无响应";
        bugService.createBugFromTestFailure(TEST_CASE_ID, EXECUTION_ID, reason, USER_ID, PROJECT_ID);

        Bug inserted = captor.getValue();
        // 状态 = OPEN
        assertThat(inserted.getStatus()).isEqualTo(BugStatus.OPEN.getCode());
        // 关联测试用例与执行
        assertThat(inserted.getTestCaseId()).isEqualTo(TEST_CASE_ID);
        assertThat(inserted.getTestExecutionId()).isEqualTo(EXECUTION_ID);
        assertThat(inserted.getProjectId()).isEqualTo(PROJECT_ID);
        // 报告人/指派人 = 执行人
        assertThat(inserted.getReporterId()).isEqualTo(USER_ID);
        assertThat(inserted.getAssigneeId()).isEqualTo(USER_ID);
        // 标题含 testCaseId，描述含 failureReason
        assertThat(inserted.getTitle()).contains(String.valueOf(TEST_CASE_ID));
        assertThat(inserted.getDescription()).contains(reason);
        // 默认严重度/优先级（高/高）
        assertThat(inserted.getSeverity()).isEqualTo(3);
        assertThat(inserted.getPriority()).isEqualTo(3);

        // insert 被调用，且记录了 OPEN 状态变更活动
        verify(bugMapper).insert(any(Bug.class));
        verify(bugActivityMapper).insert(argThat((BugActivity a) ->
                "STATUS_CHANGE".equals(a.getAction())
                        && BugStatus.OPEN.getApiValue().equals(a.getToValue())
                        && USER_ID.equals(a.getActorId())));
    }

    @Test
    @DisplayName("createBug: 应创建 Bug 并记录 OPEN 状态活动")
    void shouldCreateBug_andRecordActivity() {
        Bug bug = new Bug();
        bug.setProjectId(PROJECT_ID);
        bug.setTitle("手动创建的缺陷");
        when(bugMapper.insert(any(Bug.class))).thenAnswer(inv -> {
            ((Bug) inv.getArgument(0)).setId(BUG_ID);
            return 1;
        });

        Bug result = bugService.createBug(bug, USER_ID);

        assertThat(result.getId()).isEqualTo(BUG_ID);
        // 未传状态时默认 OPEN
        assertThat(result.getStatus()).isEqualTo(BugStatus.OPEN.getCode());
        assertThat(result.getReporterId()).isEqualTo(USER_ID);
        verify(bugMapper).insert(any(Bug.class));
        verify(bugActivityMapper).insert(any(BugActivity.class));
    }

    @Test
    @DisplayName("createBug: 缺 projectId 应抛参数错误")
    void shouldThrow_whenCreateBugWithoutProjectId() {
        Bug bug = new Bug();
        bug.setTitle("无项目");

        assertThatThrownBy(() -> bugService.createBug(bug, USER_ID))
                .isInstanceOf(BusinessException.class);
        verify(bugMapper, never()).insert(any(Bug.class));
    }

    // ==================== updateBugStatus (状态机) ====================

    @Test
    @DisplayName("updateBugStatus: 合法转移（OPEN→IN_PROGRESS）应成功")
    void shouldUpdateStatus_whenLegalTransition() {
        Bug bug = openBug(); // OPEN
        when(bugMapper.selectById(BUG_ID)).thenReturn(bug);
        when(bugMapper.updateById(any(Bug.class))).thenReturn(1);

        Bug result = bugService.updateBugStatus(BUG_ID, BugStatus.IN_PROGRESS.getCode(), USER_ID);

        assertThat(result.getStatus()).isEqualTo(BugStatus.IN_PROGRESS.getCode());
        verify(bugMapper).updateById(any(Bug.class));
        // 记录了状态变更活动（from=OPEN, to=IN_PROGRESS）
        verify(bugActivityMapper).insert(argThat((BugActivity a) ->
                "STATUS_CHANGE".equals(a.getAction())
                        && BugStatus.OPEN.getApiValue().equals(a.getFromValue())
                        && BugStatus.IN_PROGRESS.getApiValue().equals(a.getToValue())));
    }

    @Test
    @DisplayName("updateBugStatus: 非法转移（CLOSED→IN_PROGRESS）应抛 BusinessException")
    void shouldRejectIllegalStatusTransition() {
        Bug bug = closedBug(); // CLOSED
        when(bugMapper.selectById(BUG_ID)).thenReturn(bug);

        // CLOSED 只能 → REOPENED，不能 → IN_PROGRESS
        assertThatThrownBy(() -> bugService.updateBugStatus(BUG_ID, BugStatus.IN_PROGRESS.getCode(), USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("非法缺陷状态转移");

        // 非法转移不应更新缺陷、不应记录活动
        verify(bugMapper, never()).updateById(any(Bug.class));
        verify(bugActivityMapper, never()).insert(any(BugActivity.class));
    }

    @Test
    @DisplayName("updateBugStatus: 缺陷不存在应抛 DATA_NOT_FOUND")
    void shouldThrow_whenUpdateStatusOnMissingBug() {
        when(bugMapper.selectById(BUG_ID)).thenReturn(null);

        assertThatThrownBy(() -> bugService.updateBugStatus(BUG_ID, BugStatus.IN_PROGRESS.getCode(), USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("缺陷不存在");
    }

    // ==================== updateBug ====================

    @Test
    @DisplayName("updateBug: 合并非空字段")
    void shouldUpdateBug_whenPartialFieldsProvided() {
        Bug existing = openBug();
        existing.setTitle("原标题");
        when(bugMapper.selectById(BUG_ID)).thenReturn(existing);
        when(bugMapper.updateById(any(Bug.class))).thenReturn(1);

        Bug update = new Bug();
        update.setTitle("新标题");
        update.setSeverity(4);
        Bug result = bugService.updateBug(BUG_ID, update, USER_ID);

        assertThat(result.getTitle()).isEqualTo("新标题");
        assertThat(result.getSeverity()).isEqualTo(4);
        verify(bugMapper).updateById(any(Bug.class));
    }

    @Test
    @DisplayName("updateBug: 缺陷不存在应抛 DATA_NOT_FOUND")
    void shouldThrow_whenUpdateMissingBug() {
        when(bugMapper.selectById(BUG_ID)).thenReturn(null);
        Bug update = new Bug();
        update.setTitle("x");

        assertThatThrownBy(() -> bugService.updateBug(BUG_ID, update, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("缺陷不存在");
    }

    // ==================== deleteBug ====================

    @Test
    @DisplayName("deleteBug: 逻辑删除（设置 deleted=true）")
    void shouldSoftDeleteBug() {
        Bug existing = openBug();
        when(bugMapper.selectById(BUG_ID)).thenReturn(existing);
        when(bugMapper.updateById(any(Bug.class))).thenReturn(1);

        bugService.deleteBug(BUG_ID, USER_ID);

        verify(bugMapper).updateById(argThat((Bug b) ->
                BUG_ID.equals(b.getId()) && Boolean.TRUE.equals(b.getDeleted())));
    }

    @Test
    @DisplayName("deleteBug: 缺陷不存在应抛 DATA_NOT_FOUND")
    void shouldThrow_whenDeleteMissingBug() {
        when(bugMapper.selectById(BUG_ID)).thenReturn(null);

        assertThatThrownBy(() -> bugService.deleteBug(BUG_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("缺陷不存在");
    }

    // ===== fixtures =====

    private Bug openBug() {
        Bug bug = new Bug();
        bug.setId(BUG_ID);
        bug.setProjectId(PROJECT_ID);
        bug.setTitle("测试缺陷");
        bug.setStatus(BugStatus.OPEN.getCode());
        bug.setSeverity(3);
        bug.setPriority(2);
        return bug;
    }

    private Bug closedBug() {
        Bug bug = openBug();
        bug.setStatus(BugStatus.CLOSED.getCode());
        return bug;
    }
}
