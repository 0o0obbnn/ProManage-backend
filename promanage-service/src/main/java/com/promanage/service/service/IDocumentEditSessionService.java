package com.promanage.service.service;

import com.promanage.service.dto.request.HeartbeatEditSessionRequest;
import com.promanage.service.dto.request.StartEditSessionRequest;
import com.promanage.service.dto.response.EditSessionResponse;

import java.util.List;

/**
 * 文档编辑会话服务接口
 * <p>
 * 提供在线编辑会话的管理功能，包括会话创建、心跳维持、冲突检测和会话关闭
 * </p>
 */
public interface IDocumentEditSessionService {

    /**
     * 开始编辑会话
     * <p>
     * 为指定文档创建一个新的编辑会话，记录文档当前版本作为基础版本
     * </p>
     *
     * @param documentId 文档ID
     * @param request    开始编辑会话请求
     * @param editorId   编辑者用户ID
     * @return 编辑会话响应
     */
    EditSessionResponse startSession(Long documentId, StartEditSessionRequest request, Long editorId);

    /**
     * 发送心跳
     * <p>
     * 更新会话的最后心跳时间，检测版本冲突（文档版本是否变化）
     * </p>
     *
     * @param sessionId 会话唯一标识符
     * @param request   心跳请求
     * @param editorId  编辑者用户ID
     * @return 编辑会话响应
     */
    EditSessionResponse heartbeat(String sessionId, HeartbeatEditSessionRequest request, Long editorId);

    /**
     * 关闭编辑会话
     * <p>
     * 正常结束编辑会话，释放编辑锁
     * </p>
     *
     * @param sessionId 会话唯一标识符
     * @param editorId  编辑者用户ID
     * @return 编辑会话响应
     */
    EditSessionResponse closeSession(String sessionId, Long editorId);

    /**
     * 获取文档的活跃编辑会话列表
     * <p>
     * 查询指定文档的所有活跃编辑会话（用于展示协作者列表）
     * </p>
     *
     * @param documentId 文档ID
     * @param editorId   当前用户ID
     * @return 活跃编辑会话列表
     */
    List<EditSessionResponse> listActiveSessions(Long documentId, Long editorId);
}
