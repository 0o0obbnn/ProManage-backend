package com.promanage.service;

import com.promanage.common.result.PageResult;
import com.promanage.service.entity.Bug;
import com.promanage.service.entity.BugActivity;

import java.util.List;

/**
 * 缺陷服务接口（B9：测试 FAIL 自动建 Bug + Bug CRUD + 评论/活动）。
 *
 * <p>对 {@code BugController} 原先直接注入 {@code BugMapper}/{@code BugActivityMapper}
 * 的分层问题进行收口：所有持久化操作由本服务统一封装，
 * 内部维护 {@link BugActivity} 事件记录。</p>
 *
 * @author ProManage Team
 * @since M1-08
 */
public interface IBugService {

    /**
     * 查询单个缺陷。不存在时返回 {@code null}（由调用方按需抛业务异常）。
     */
    Bug getBugById(Long id);

    /**
     * 分页查询缺陷列表。
     *
     * @param projectId 项目ID（必填）
     * @param status    状态码（可为空）
     * @param severity  严重程度码（可为空）
     * @param page      页码（从 1 起）
     * @param pageSize  每页大小
     */
    PageResult<Bug> listBugs(Long projectId, Integer status, Integer severity,
                             int page, int pageSize);

    /**
     * 创建缺陷。创建时自动记录 OPEN 状态变更事件。
     *
     * @param bug       已填充字段的缺陷实体（projectId/status/severity/priority 等）
     * @param creatorId 创建人（同时也是 reporter）
     * @return 已持久化的缺陷（含生成的 id）
     */
    Bug createBug(Bug bug, Long creatorId);

    /**
     * 更新缺陷（不包含状态变更，状态变更请用 {@link #updateBugStatus}）。
     *
     * @param id          缺陷ID
     * @param update      待合并的更新（非空字段覆盖原值）
     * @param operatorId  操作人
     * @return 更新后的缺陷
     */
    Bug updateBug(Long id, Bug update, Long operatorId);

    /**
     * 逻辑删除缺陷。
     */
    void deleteBug(Long id, Long operatorId);

    /**
     * 缺陷状态变更（走状态机校验）。非法转移抛
     * {@link com.promanage.common.exception.BusinessException}。
     * 内部自动记录 STATUS_CHANGE 事件。
     *
     * @param id        缺陷ID
     * @param newStatus 目标状态码（{@link com.promanage.common.enums.BugStatus#getCode()}）
     * @param operatorId 操作人
     * @return 更新后的缺陷
     */
    Bug updateBugStatus(Long id, Integer newStatus, Long operatorId);

    /**
     * B9：测试用例执行失败时自动创建 Bug。
     * <p>
     * 创建一个 OPEN 状态的缺陷：标题含测试用例ID，描述含失败原因，
     * 并关联 testCaseId / testExecutionId，reporter 为执行人。
     * 自动建 Bug 失败不应阻断用例执行主流程，调用方应捕获并降级。
     * </p>
     *
     * @param testCaseId      触发失败的测试用例ID
     * @param testExecutionId 关联的测试执行记录ID
     * @param failureReason   失败原因（写入描述）
     * @param creatorId       创建人（通常为执行人）
     * @param projectId       所属项目ID
     */
    void createBugFromTestFailure(Long testCaseId, Long testExecutionId,
                                  String failureReason, Long creatorId, Long projectId);

    // ===== M3: 列表查询/批量删除/评论/活动 =====

    /**
     * M3: 高级列表查询（支持 keyword/assigneeId）。
     */
    PageResult<Bug> listBugsFiltered(Long projectId, String keyword,
                                     Long assigneeId, Integer status, Integer severity,
                                     Integer priority, int page, int pageSize);

    /**
     * M3: 批量删除（逐个校验存在后逻辑删除）。
     */
    void batchDeleteBugs(List<Long> ids, Long operatorId);

    /**
     * M3: 获取缺陷评论列表（BugActivity action=COMMENT）。
     */
    List<BugActivity> listBugComments(Long bugId);

    /**
     * M3: 发表评论（创建 BugActivity action=COMMENT）。
     */
    BugActivity addBugComment(Long bugId, String content, Long authorId);

    /**
     * M3: 删除评论。
     */
    void deleteBugComment(Long commentId);

    /**
     * M3: 获取缺陷全部活动历史。
     */
    List<BugActivity> listBugActivities(Long bugId);
}
