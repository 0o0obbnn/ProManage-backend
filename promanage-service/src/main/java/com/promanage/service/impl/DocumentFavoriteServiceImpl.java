package com.promanage.service.impl;

import com.promanage.service.entity.DocumentFavorite;
import com.promanage.service.mapper.DocumentFavoriteMapper;
import com.promanage.service.IDocumentFavoriteService;
import com.promanage.service.IDocumentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 文档收藏服务实现类。
 * <p>
 * 负责用户对文档的收藏/取消收藏、收藏状态查询与收藏数量统计，
 * 并在收藏前复用文档服务进行访问权限校验。
 * </p>
 */
@Slf4j
@Service
public class DocumentFavoriteServiceImpl implements IDocumentFavoriteService {

    private final DocumentFavoriteMapper documentFavoriteMapper;
    private final IDocumentService documentService;

    public DocumentFavoriteServiceImpl(final DocumentFavoriteMapper documentFavoriteMapper,
                                       @Lazy final IDocumentService documentService) {
        this.documentFavoriteMapper = documentFavoriteMapper;
        this.documentService = documentService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleFavorite(final Long documentId, final Long userId, final boolean favorite) {
        log.info("{}文档, documentId={}, userId={}", favorite ? "收藏" : "取消收藏", documentId, userId);

        // 权限检查 - 验证用户有权访问此文档
        // Note: documentService.getById will throw an exception if the user doesn't have access
        documentService.getById(documentId, userId, false);

        if (favorite) {
            favoriteDocument(documentId, userId);
        } else {
            unfavoriteDocument(documentId, userId);
        }
    }

    @Override
    public boolean isFavorited(final Long documentId, final Long userId) {
        log.info("检查文档是否已收藏, documentId={}, userId={}", documentId, userId);
        try {
            final int count = documentFavoriteMapper.countByDocumentIdAndUserId(documentId, userId);
            final boolean isFavorited = count > 0;
            log.info("文档收藏状态: {}, documentId={}, userId={}", isFavorited, documentId, userId);
            return isFavorited;
        } catch (Exception e) {
            log.error("检查文档收藏状态失败, documentId={}, userId={}", documentId, userId, e);
            return false;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public int getFavoriteCount(final Long documentId) {
        log.info("获取文档收藏数量, documentId={}", documentId);
        try {
            final int count = documentFavoriteMapper.countByDocumentId(documentId);
            log.info("文档收藏数量: {}, documentId={}", count, documentId);
            return count;
        } catch (Exception e) {
            log.error("获取文档收藏数量失败, documentId={}", documentId, e);
            return 0;
        }
    }

    private void favoriteDocument(final Long documentId, final Long userId) {
        // 检查是否已经收藏
        final int existingCount = documentFavoriteMapper.countByDocumentIdAndUserId(documentId, userId);
        if (existingCount > 0) {
            log.warn("文档已经被收藏, documentId={}, userId={}", documentId, userId);
            // This is not an exceptional case, just return.
            return;
        }

        // 创建收藏记录
        final DocumentFavorite favorite = new DocumentFavorite();
        favorite.setDocumentId(documentId);
        favorite.setUserId(userId);
        favorite.setCreatedAt(LocalDateTime.now());

        documentFavoriteMapper.insert(favorite);
        log.info("文档收藏成功, documentId={}, userId={}", documentId, userId);
    }

    private void unfavoriteDocument(final Long documentId, final Long userId) {
        // 删除收藏记录
        final int deletedCount = documentFavoriteMapper.deleteByDocumentIdAndUserId(documentId, userId);
        if (deletedCount > 0) {
            log.info("取消收藏成功, documentId={}, userId={}", documentId, userId);
        } else {
            log.warn("取消收藏失败, 收藏记录不存在, documentId={}, userId={}", documentId, userId);
        }
    }
}
