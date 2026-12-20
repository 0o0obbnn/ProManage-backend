package com.promanage.service.impl;

import com.promanage.service.impl.TestCaseServiceImpl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.service.entity.TestCase;
import com.promanage.service.entity.TestExecution;
import com.promanage.service.mapper.TestCaseMapper;
import com.promanage.service.mapper.TestExecutionMapper;
import com.promanage.service.IProjectService;
import com.promanage.service.ITestCaseService;
import com.promanage.service.IBugService;
import com.promanage.service.impl.TestCaseImportExportHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TestCaseServiceImpl 单元测试")
@SuppressWarnings("unchecked")
class TestCaseServiceImplTest {

    @Mock
    private TestCaseMapper testCaseMapper;

    @Mock
    private TestExecutionMapper testExecutionMapper;

    @Mock
    private IProjectService projectService;

    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Mock
    private TestCaseImportExportHelper importExportHelper;

    @Mock
    private IBugService bugService;

    @InjectMocks
    private TestCaseServiceImpl testCaseService;

    private TestCase testCase;
    private TestExecution testExecution;
    private static final Long TEST_CASE_ID = 1L;
    private static final Long PROJECT_ID = 10L;
    private static final Long USER_ID = 100L;

    @BeforeEach
    void setUp() {
        testCase = new TestCase();
        testCase.setId(TEST_CASE_ID);
        testCase.setProjectId(PROJECT_ID);
        testCase.setTitle("测试登录功能");
        testCase.setDescription("验证用户登录流程");
        testCase.setPreconditions("用户已注册");
        testCase.setSteps("1. 打开登录页面 2. 输入用户名密码 3. 点击登录");
        testCase.setExpectedResult("登录成功，跳转到首页");
        testCase.setType("FUNCTIONAL");
        testCase.setStatus(0);
        testCase.setPriority(1);
        testCase.setModule("用户模块");
        testCase.setCreatorId(USER_ID);
        testCase.setAssigneeId(USER_ID);
        testCase.setCreateTime(LocalDateTime.now());
        testCase.setUpdateTime(LocalDateTime.now());
        testCase.setDeleted(false);

        testExecution = new TestExecution();
        testExecution.setId(1L);
        testExecution.setTestCaseId(TEST_CASE_ID);
        testExecution.setExecutorId(USER_ID);
        testExecution.setResult(0);
        testExecution.setActualResult("实际结果符合预期");
        testExecution.setCreateTime(LocalDateTime.now());
        testExecution.setDeleted(false);
    }

    @Test
    @DisplayName("should create test case successfully")
    void shouldCreateTestCase_whenValidDataProvided() {
        // given
        when(testCaseMapper.insert(Mockito.<TestCase>any())).thenReturn(1);

        // when
        Long result = testCaseService.createTestCase(testCase);

        // then
        assertThat(result).isEqualTo(TEST_CASE_ID);
        verify(testCaseMapper).insert(Mockito.<TestCase>any());
    }

    @Test
    @DisplayName("should get test case by id successfully")
    void shouldGetTestCaseById_whenTestCaseExists() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when
        TestCase result = testCaseService.getTestCaseById(TEST_CASE_ID);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(TEST_CASE_ID);
        assertThat(result.getTitle()).isEqualTo("测试登录功能");
        verify(testCaseMapper).selectById(TEST_CASE_ID);
    }

    @Test
    @DisplayName("should throw exception when test case not found")
    void shouldThrowException_whenTestCaseNotFound() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(null);

        // when & then
        assertThatThrownBy(() -> testCaseService.getTestCaseById(TEST_CASE_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("测试用例不存在");
    }

    @Test
    @DisplayName("should update test case successfully")
    void shouldUpdateTestCase_whenValidDataProvided() {
        // given
        testCase.setTitle("更新后的标题");
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.updateTestCase(testCase);

        // then
        verify(testCaseMapper).updateById(Mockito.<TestCase>any());
    }

    @Test
    @DisplayName("should delete test case successfully")
    void shouldDeleteTestCase_whenValidIdProvided() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.deleteTestCase(TEST_CASE_ID, USER_ID);

        // then
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> 
            tc.getId().equals(TEST_CASE_ID) && 
            tc.getDeleted() != null && tc.getDeleted()
        ));
    }

    @Test
    @DisplayName("should list test cases with filters")
    void shouldListTestCases_whenFiltersProvided() {
        // given
        Page<TestCase> page = new Page<>(1, 20);
        page.setRecords(Arrays.asList(testCase));
        page.setTotal(1);
        
        when(testCaseMapper.selectPage(any(Page.class), any())).thenReturn(page);

        // when
        PageResult<TestCase> result = testCaseService.listTestCases(
            PROJECT_ID, 1, 20, 0, 1, "FUNCTIONAL", USER_ID, USER_ID, "用户模块", "登录", null
        );

        // then
        assertThat(result).isNotNull();
        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getList()).hasSize(1);
        verify(testCaseMapper).selectPage(any(Page.class), any());
    }

    @Test
    @DisplayName("should list test cases by assignee")
    void shouldListTestCasesByAssignee_whenAssigneeIdProvided() {
        // given
        Page<TestCase> page = new Page<>(1, 20);
        page.setRecords(Arrays.asList(testCase));
        page.setTotal(1);
        
        when(testCaseMapper.selectPage(any(Page.class), any())).thenReturn(page);

        // when
        PageResult<TestCase> result = testCaseService.listTestCasesByAssignee(USER_ID, 1, 20, 0);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getTotal()).isEqualTo(1);
        verify(testCaseMapper).selectPage(any(Page.class), any());
    }

    @Test
    @DisplayName("should list test cases by creator")
    void shouldListTestCasesByCreator_whenCreatorIdProvided() {
        // given
        Page<TestCase> page = new Page<>(1, 20);
        page.setRecords(Arrays.asList(testCase));
        page.setTotal(1);
        
        when(testCaseMapper.selectPage(any(Page.class), any())).thenReturn(page);

        // when
        PageResult<TestCase> result = testCaseService.listTestCasesByCreator(USER_ID, 1, 20, 0);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getTotal()).isEqualTo(1);
        verify(testCaseMapper).selectPage(any(Page.class), any());
    }

    // ==================== Execute Operations ====================

    @Test
    @DisplayName("should execute test case with PASS result")
    void shouldExecuteTestCase_whenPassResultProvided() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);
        when(testExecutionMapper.insert((TestExecution) any())).thenReturn(1);
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.executeTestCase(
            TEST_CASE_ID, "PASS", "实际结果符合预期", null, 
            30, "Chrome 120", "测试通过", null, USER_ID
        );

        // then
        verify(testExecutionMapper).insert((TestExecution) any());
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> tc.getStatus() == 3));
    }

    @Test
    @DisplayName("should execute test case with FAIL result")
    void shouldExecuteTestCase_whenFailResultProvided() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);
        when(testExecutionMapper.insert((TestExecution) any())).thenReturn(1);
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.executeTestCase(
            TEST_CASE_ID, "FAIL", "实际结果不符合预期", "按钮点击无响应", 
            45, "Chrome 120", "发现bug", null, USER_ID
        );

        // then
        verify(testExecutionMapper).insert((TestExecution) any());
        verify(testCaseMapper).updateById(argThat((TestCase tc) ->
            tc.getStatus() == 4 && tc.getFailureReason() != null
        ));
        // B9: 测试 FAIL 应自动触发创建 Bug（传 testCaseId/projectId；executionId 在单测中未被 MyBatis 回填）
        verify(bugService).createBugFromTestFailure(eq(TEST_CASE_ID), any(),
                eq("按钮点击无响应"), eq(USER_ID), eq(PROJECT_ID));
    }

    @Test
    @DisplayName("should throw exception for invalid result")
    void shouldThrowException_whenInvalidResultProvided() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when & then
        assertThatThrownBy(() -> testCaseService.executeTestCase(
            TEST_CASE_ID, "INVALID", null, null, 
            null, null, null, null, USER_ID
        ))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无效的执行结果");
    }

    @Test
    @DisplayName("should update test case status")
    void shouldUpdateTestCaseStatus_whenValidStatusProvided() {
        // given
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.updateTestCaseStatus(TEST_CASE_ID, 2, USER_ID);

        // then
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> tc.getStatus() == 2));
    }

    @Test
    @DisplayName("should assign test case to user")
    void shouldAssignTestCase_whenValidAssigneeProvided() {
        // given
        Long newAssigneeId = 200L;
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.assignTestCase(TEST_CASE_ID, newAssigneeId, USER_ID);

        // then
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> 
            tc.getAssigneeId().equals(newAssigneeId)
        ));
    }

    @Test
    @DisplayName("should batch assign test cases")
    void shouldBatchAssignTestCases_whenValidIdsProvided() {
        // given
        List<Long> testCaseIds = Arrays.asList(1L, 2L, 3L);
        Long newAssigneeId = 200L;
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.batchAssignTestCases(testCaseIds, newAssigneeId, USER_ID);

        // then
        verify(testCaseMapper, times(3)).updateById(Mockito.<TestCase>any());
    }

    // ==================== Copy Operations ====================

    @Test
    @DisplayName("should copy test case successfully")
    void shouldCopyTestCase_whenValidDataProvided() {
        // given
        String newTitle = "复制后的测试用例";
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);
        when(projectService.isMember(anyLong(), anyLong())).thenReturn(true);
        when(testCaseMapper.insert(Mockito.<TestCase>any())).thenAnswer(invocation -> {
            TestCase tc = invocation.getArgument(0);
            tc.setId(2L);
            return 1;
        });

        // when
        Long newId = testCaseService.copyTestCase(TEST_CASE_ID, newTitle, USER_ID);

        // then
        assertThat(newId).isEqualTo(2L);
        verify(testCaseMapper).insert(argThat((TestCase tc) -> 
            tc.getTitle().equals(newTitle) && 
            tc.getStatus() == 0 && // Draft status
            tc.getDeleted() != null && !tc.getDeleted()
        ));
    }

    @Test
    @DisplayName("should list test case execution history")
    void shouldListExecutionHistory_whenTestCaseIdProvided() {
        // given
        Page<TestExecution> page = new Page<>(1, 20);
        page.setRecords(Arrays.asList(testExecution));
        page.setTotal(1);
        
        when(testExecutionMapper.selectPage(any(Page.class), any())).thenReturn(page);

        // when
        PageResult<ITestCaseService.TestCaseExecutionHistory> result = 
            testCaseService.listTestCaseExecutionHistory(TEST_CASE_ID, 1, 20);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getList().get(0).getResult()).isEqualTo("PASS");
        verify(testExecutionMapper).selectPage(any(Page.class), any());
    }

    @Test
    @DisplayName("should get test case statistics")
    void shouldGetTestCaseStatistics_whenProjectIdProvided() {
        // given
        Map<String, Object> statsMap = Map.of(
            "totalcount", 10,
            "draftcount", 2,
            "pendingcount", 3,
            "inprogresscount", 1,
            "passedcount", 3,
            "failedcount", 1,
            "blockedcount", 0,
            "skippedcount", 0,
            "totalexecutions", 15
        );
        when(testExecutionMapper.getProjectStatistics(PROJECT_ID)).thenReturn(statsMap);

        // when
        ITestCaseService.TestCaseStatistics result = testCaseService.getTestCaseStatistics(PROJECT_ID);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getTotalCount()).isEqualTo(10);
        assertThat(result.getPassedCount()).isEqualTo(3);
        assertThat(result.getPassRate()).isEqualTo(30.0); // 3/10 * 100
    }

    @Test
    @DisplayName("should get test case execution statistics")
    void shouldGetExecutionStatistics_whenTestCaseIdProvided() {
        // given
        Map<String, Object> statsMap = Map.of(
            "total", 5,
            "pass", 3,
            "fail", 1,
            "block", 1,
            "skip", 0,
            "avgtime", 25.5
        );
        when(testExecutionMapper.getExecutionStatistics(TEST_CASE_ID)).thenReturn(statsMap);
        when(testExecutionMapper.selectOne(any())).thenReturn(testExecution);

        // when
        ITestCaseService.TestCaseExecutionStatistics result = 
            testCaseService.getTestCaseExecutionStatistics(TEST_CASE_ID);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getTotalExecutions()).isEqualTo(5);
        assertThat(result.getPassCount()).isEqualTo(3);
        assertThat(result.getPassRate()).isEqualTo(60.0); // 3/5 * 100
        assertThat(result.getAverageExecutionTime()).isEqualTo(25.5);
    }

    @Test
    @DisplayName("should allow view permission for project member")
    void shouldAllowViewPermission_whenUserIsProjectMember() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);
        when(projectService.isMember(PROJECT_ID, USER_ID)).thenReturn(true);

        // when
        boolean result = testCaseService.hasTestCaseViewPermission(TEST_CASE_ID, USER_ID);

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("should deny view permission for deleted test case")
    void shouldDenyViewPermission_whenTestCaseIsDeleted() {
        // given
        testCase.setDeleted(true);
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when
        boolean result = testCaseService.hasTestCaseViewPermission(TEST_CASE_ID, USER_ID);

        // then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("should allow edit permission for creator")
    void shouldAllowEditPermission_whenUserIsCreator() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when
        boolean result = testCaseService.hasTestCaseEditPermission(TEST_CASE_ID, USER_ID);

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("should allow edit permission for assignee")
    void shouldAllowEditPermission_whenUserIsAssignee() {
        // given
        Long assigneeId = 200L;
        testCase.setCreatorId(300L); // Different creator
        testCase.setAssigneeId(assigneeId);
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when
        boolean result = testCaseService.hasTestCaseEditPermission(TEST_CASE_ID, assigneeId);

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("should allow delete permission for creator only")
    void shouldAllowDeletePermission_whenUserIsCreator() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when
        boolean result = testCaseService.hasTestCaseDeletePermission(TEST_CASE_ID, USER_ID);

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("should deny delete permission for non-creator")
    void shouldDenyDeletePermission_whenUserIsNotCreator() {
        // given
        Long otherUserId = 200L;
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when
        boolean result = testCaseService.hasTestCaseDeletePermission(TEST_CASE_ID, otherUserId);

        // then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("should allow execute permission for assignee")
    void shouldAllowExecutePermission_whenUserIsAssignee() {
        // given
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        // when
        boolean result = testCaseService.hasTestCaseExecutePermission(TEST_CASE_ID, USER_ID);

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("should allow project view permission for member")
    void shouldAllowProjectViewPermission_whenUserIsMember() {
        // given
        when(projectService.isMember(PROJECT_ID, USER_ID)).thenReturn(true);

        // when
        boolean result = testCaseService.hasProjectTestCaseViewPermission(PROJECT_ID, USER_ID);

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("should allow project create permission for member")
    void shouldAllowProjectCreatePermission_whenUserIsMember() {
        // given
        when(projectService.isMember(PROJECT_ID, USER_ID)).thenReturn(true);

        // when
        boolean result = testCaseService.hasProjectTestCaseCreatePermission(PROJECT_ID, USER_ID);

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("should throw exception for empty test cases export")
    void shouldThrowException_whenNoTestCasesToExport() {
        // given
        when(importExportHelper.exportTestCases(PROJECT_ID, null, "CSV"))
                .thenThrow(new BusinessException("没有找到需要导出的测试用例"));

        // when & then
        assertThatThrownBy(() -> testCaseService.exportTestCases(PROJECT_ID, null, "CSV"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("没有找到需要导出的测试用例");
    }

    @Test
    @DisplayName("should throw exception for unsupported export format")
    void shouldThrowException_whenUnsupportedFormatProvided() {
        // given
        when(importExportHelper.exportTestCases(PROJECT_ID, Arrays.asList(TEST_CASE_ID), "PDF"))
                .thenThrow(new BusinessException("当前环境未启用PDF导出"));

        // when & then
        assertThatThrownBy(() -> testCaseService.exportTestCases(PROJECT_ID, Arrays.asList(TEST_CASE_ID), "PDF"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("当前环境未启用PDF导出");
    }

    @Test
    @DisplayName("should return error for empty file url")
    void shouldReturnError_whenEmptyFileUrlProvided() {
        // given
        ITestCaseService.TestCaseImportResult errorResult = new ITestCaseService.TestCaseImportResult();
        errorResult.setErrorMessages(Arrays.asList("导入失败: 文件地址不能为空"));
        when(importExportHelper.importTestCases(PROJECT_ID, "", USER_ID)).thenReturn(errorResult);

        // when & then
        ITestCaseService.TestCaseImportResult result = testCaseService.importTestCases(PROJECT_ID, "", USER_ID);

        assertThat(result.getErrorMessages()).isNotEmpty();
        assertThat(result.getErrorMessages().get(0)).contains("文件地址不能为空");
    }

    @Test
    @DisplayName("should return error for non-existent file")
    void shouldReturnError_whenFileNotExists() {
        // given
        ITestCaseService.TestCaseImportResult errorResult = new ITestCaseService.TestCaseImportResult();
        errorResult.setErrorMessages(Arrays.asList("导入失败: 文件不存在"));
        when(importExportHelper.importTestCases(PROJECT_ID, "/exports/nonexistent.csv", USER_ID))
                .thenReturn(errorResult);

        // when & then
        ITestCaseService.TestCaseImportResult result = testCaseService.importTestCases(
            PROJECT_ID, "/exports/nonexistent.csv", USER_ID
        );

        assertThat(result.getErrorMessages()).isNotEmpty();
        assertThat(result.getErrorMessages().get(0)).contains("文件不存在");
    }

    @Test
    @DisplayName("should batch update test case status")
    void shouldBatchUpdateStatus_whenValidIdsProvided() {
        // given
        List<Long> testCaseIds = Arrays.asList(1L, 2L, 3L);
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.batchUpdateTestCaseStatus(testCaseIds, 2, USER_ID);

        // then
        verify(testCaseMapper, times(3)).updateById(Mockito.<TestCase>any());
    }

    @Test
    @DisplayName("should batch delete test cases")
    void shouldBatchDeleteTestCases_whenValidIdsProvided() {
        // given
        List<Long> testCaseIds = Arrays.asList(1L, 2L, 3L);
        when(testCaseMapper.selectById(anyLong())).thenReturn(testCase);
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        // when
        testCaseService.batchDeleteTestCases(testCaseIds, USER_ID);

        // then
        verify(testCaseMapper, times(3)).updateById(argThat((TestCase tc) -> 
            tc.getDeleted() != null && tc.getDeleted()
        ));
    }

    @Test
    @DisplayName("should map result string to code correctly")
    void shouldMapResultStringToCode() {
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);
        when(testExecutionMapper.insert((TestExecution) any())).thenReturn(1);
        when(testCaseMapper.updateById(Mockito.<TestCase>any())).thenReturn(1);

        testCaseService.executeTestCase(TEST_CASE_ID, "PASS", null, null, null, null, null, null, USER_ID);
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> tc.getStatus() == 3));

        testCaseService.executeTestCase(TEST_CASE_ID, "FAIL", null, null, null, null, null, null, USER_ID);
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> tc.getStatus() == 4));

        testCaseService.executeTestCase(TEST_CASE_ID, "BLOCK", null, null, null, null, null, null, USER_ID);
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> tc.getStatus() == 5));

        testCaseService.executeTestCase(TEST_CASE_ID, "SKIP", null, null, null, null, null, null, USER_ID);
        verify(testCaseMapper).updateById(argThat((TestCase tc) -> tc.getStatus() == 6));
    }

    @Test
    @DisplayName("should handle null result in execute")
    void shouldThrowException_whenNullResultProvided() {
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(testCase);

        assertThatThrownBy(() -> testCaseService.executeTestCase(
            TEST_CASE_ID, null, null, null, null, null, null, null, USER_ID
        ))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("执行结果不能为空");
    }

    // ==================== 对象级权限校验 (SP-2 S7) ====================

    @Test
    @DisplayName("deleteTestCase - 非创建者无权删除 (SP-2 S7)")
    void shouldThrowForbidden_whenDeleteTestCaseByNonCreator() {
        // given: 用例创建者为 USER_ID(100),操作者 999 非创建者 → hasTestCaseDeletePermission=false
        TestCase owned = new TestCase();
        owned.setId(TEST_CASE_ID);
        owned.setCreatorId(USER_ID);
        owned.setDeleted(false);
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(owned);

        // when & then
        assertThatThrownBy(() -> testCaseService.deleteTestCase(TEST_CASE_ID, 999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权");
        verify(testCaseMapper, never()).updateById(any(TestCase.class));
    }

    @Test
    @DisplayName("executeTestCase - 无权用户禁止执行 (SP-2 S7)")
    void shouldThrowForbidden_whenExecuteTestCaseByUnauthorizedUser() {
        // given: 指派人为 USER_ID(100),操作者 999 非指派、非项目成员(默认 isMember=false)
        TestCase owned = new TestCase();
        owned.setId(TEST_CASE_ID);
        owned.setProjectId(PROJECT_ID);
        owned.setCreatorId(USER_ID);
        owned.setAssigneeId(USER_ID);
        owned.setDeleted(false);
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(owned);

        // when & then
        assertThatThrownBy(() -> testCaseService.executeTestCase(
                TEST_CASE_ID, "PASS", null, null, null, null, null, null, 999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权");
        verify(testExecutionMapper, never()).insert(any(TestExecution.class));
    }

    @Test
    @DisplayName("copyTestCase - 无权查看源用例禁止复制 (SP-2 S7)")
    void shouldThrowForbidden_whenCopyTestCaseWithoutViewPermission() {
        // given: 操作者 999 非项目成员(默认 isMember=false)→ hasTestCaseViewPermission=false
        TestCase owned = new TestCase();
        owned.setId(TEST_CASE_ID);
        owned.setProjectId(PROJECT_ID);
        owned.setCreatorId(USER_ID);
        owned.setDeleted(false);
        when(testCaseMapper.selectById(TEST_CASE_ID)).thenReturn(owned);

        // when & then
        assertThatThrownBy(() -> testCaseService.copyTestCase(TEST_CASE_ID, "副本", 999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权");
        verify(testCaseMapper, never()).insert(any(TestCase.class));
    }
}
