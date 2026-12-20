package com.promanage.common.event;

import lombok.Getter;
import lombok.Setter;

/**
 * 变更审批通过领域事件（ADR0005 / F1）
 * <p>
 * 变更请求审批通过后由 {@code ChangeRequestServiceImpl.approveChangeRequest} 发布。
 * 由 {@code OutboxRelay} 投递给订阅 {@code change.approved} 的消费者（通知/审计），
 * 携带足够载荷以驱动通知与审计逻辑，无需消费者回查聚合。
 * </p>
 *
 * @author ProManage Team
 */
@Getter
@Setter
public class ChangeApprovedEvent extends DomainEvent {

    private static final long serialVersionUID = 1L;

    /**
     * 变更请求ID（与 aggregateId 相同，单独保留以便消费方语义清晰）
     */
    private Long changeRequestId;

    /**
     * 审批人ID
     */
    private Long approverId;

    /**
     * 变更申请人ID（接收通知的人）
     */
    private Long requesterId;

    /**
     * 变更请求标题
     */
    private String changeRequestTitle;

    /**
     * 所属项目ID
     */
    private Long projectId;

    public ChangeApprovedEvent(final Long changeRequestId, final Long approverId, final Long requesterId,
                               final String changeRequestTitle, final Long projectId) {
        super("ChangeRequest", changeRequestId, "change.approved");
        this.changeRequestId = changeRequestId;
        this.approverId = approverId;
        this.requesterId = requesterId;
        this.changeRequestTitle = changeRequestTitle;
        this.projectId = projectId;
    }

    /**
     * 无参构造，供 Jackson 反序列化（投递器从 outbox payload 还原）。
     */
    protected ChangeApprovedEvent() {
        super("ChangeRequest", null, "change.approved");
    }
}
