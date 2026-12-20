package com.promanage.service;

import com.promanage.common.result.PageResult;

import java.util.List;
import java.util.Map;

/**
 * 协作收件箱服务
 */
public interface IInboxService {

    PageResult<Map<String, Object>> listInboxItems(Long userId,
                                                   Integer page,
                                                   Integer pageSize,
                                                   String type,
                                                   String status,
                                                   String priority,
                                                   String assignee);

    Map<String, Object> getInboxItemDetail(Long userId, Long itemId);

    BatchActionResult batchMarkRead(Long userId, List<Long> itemIds);

    BatchActionResult batchClaim(Long userId, List<Long> itemIds);

    BatchActionResult batchArchive(Long userId, List<Long> itemIds);

    PageResult<Map<String, Object>> listApprovals(Long userId,
                                                  Integer page,
                                                  Integer pageSize,
                                                  String riskLevel);

    boolean approve(Long userId, Long approvalId, String comment);

    boolean reject(Long userId, Long approvalId, String comment);

    boolean reassign(Long userId, Long approvalId, Long targetAssigneeId, String comment);

    class BatchActionResult {
        private final boolean success;
        private final int affectedCount;

        public BatchActionResult(final boolean success, final int affectedCount) {
            this.success = success;
            this.affectedCount = affectedCount;
        }

        public boolean isSuccess() {
            return success;
        }

        public int getAffectedCount() {
            return affectedCount;
        }
    }
}
