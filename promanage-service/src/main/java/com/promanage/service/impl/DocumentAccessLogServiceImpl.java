package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentAccessLog;
import com.promanage.service.mapper.DocumentAccessLogMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentAccessLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 文档访问日志服务实现类。
 * <p>
 * 负责记录用户对文档的访问行为（查看、编辑、下载），
 * 并提供基于访问历史的最近文档查询功能。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentAccessLogServiceImpl implements IDocumentAccessLogService {

    private final DocumentAccessLogMapper documentAccessLogMapper;
    private final DocumentMapper documentMapper;

    @Override
    public void recordAccess(final Long userId, final Long documentId, final String accessType) {
        if (userId == null || documentId == null) {
            log.warn("记录文档访问日志参数不完整, userId={}, documentId={}", userId, documentId);
            return;
        }

        final DocumentAccessLog accessLog = new DocumentAccessLog();
        accessLog.setUserId(userId);
        accessLog.setDocumentId(documentId);
        accessLog.setAccessType(accessType);
        accessLog.setAccessedAt(LocalDateTime.now());

        documentAccessLogMapper.insert(accessLog);
        log.debug("记录文档访问日志, userId={}, documentId={}, accessType={}", userId, documentId, accessType);
    }

    @Override
    public List<Document> getRecentAccessedDocuments(final Long userId, final int limit) {
        if (userId == null) {
            return Collections.emptyList();
        }

        final List<Long> documentIds = documentAccessLogMapper.findRecentAccessedDocumentIds(userId, limit);

        if (documentIds == null || documentIds.isEmpty()) {
            return Collections.emptyList();
        }

        // Fetch documents by IDs, excluding soft-deleted ones
        final List<Document> documents = documentMapper.selectList(
                new LambdaQueryWrapper<Document>()
                        .in(Document::getId, documentIds)
                        .eq(Document::getDeleted, false)
        );

        // Preserve ordering by most recent access (MyBatis-Plus selectList does not
        // preserve the IN clause ordering, so we sort manually)
        documents.sort((a, b) -> {
            final int indexA = documentIds.indexOf(a.getId());
            final int indexB = documentIds.indexOf(b.getId());
            return Integer.compare(indexA, indexB);
        });

        return documents;
    }
}
