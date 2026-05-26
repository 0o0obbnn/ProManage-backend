package com.promanage.service.service;

import com.promanage.service.dto.request.CompleteUploadSessionRequest;
import com.promanage.service.dto.request.StartUploadSessionRequest;
import com.promanage.service.dto.response.UploadSessionResponse;

/**
 * 文档上传会话服务接口
 * <p>
 * 提供可恢复分片上传会话的管理功能，包括会话创建、分块上传、进度查询和会话完成
 * </p>
 */
public interface IDocumentUploadSessionService {

    /**
     * 开始上传会话
     * <p>
     * 创建一个新的分片上传会话，初始化会话元数据并返回会话信息
     * </p>
     *
     * @param request    开始上传会话请求
     * @param uploaderId 上传人ID
     * @return 上传会话响应
     */
    UploadSessionResponse startSession(StartUploadSessionRequest request, Long uploaderId);

    /**
     * 追加分块
     * <p>
     * 将分块数据追加到上传会话中，更新已上传字节数和块数
     * </p>
     *
     * @param sessionId  会话唯一标识符
     * @param chunkData  分块数据
     * @param chunkIndex 分块索引（从0开始）
     * @param uploaderId 上传人ID
     * @return 上传会话响应
     */
    UploadSessionResponse appendChunk(String sessionId, byte[] chunkData, int chunkIndex, Long uploaderId);

    /**
     * 完成上传会话
     * <p>
     * 组装所有分块，上传到MinIO，创建文档记录，并更新会话状态为已完成
     * </p>
     *
     * @param sessionId  会话唯一标识符
     * @param uploaderId 上传人ID
     * @return 上传会话响应
     */
    UploadSessionResponse completeSession(String sessionId, Long uploaderId);

    /**
     * 获取上传进度
     * <p>
     * 查询上传会话的当前进度和状态
     * </p>
     *
     * @param sessionId  会话唯一标识符
     * @param uploaderId 上传人ID
     * @return 上传会话响应
     */
    UploadSessionResponse getProgress(String sessionId, Long uploaderId);
}
