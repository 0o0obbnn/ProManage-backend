package com.promanage.service.impl;

import com.promanage.service.IDocumentViewCountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 文档统计服务。
 * <p>
 * 负责文档相关的统计功能，包括：
 * <ul>
 *   <li>浏览次数统计</li>
 *   <li>周浏览量统计</li>
 *   <li>收藏统计</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentStatisticsService {

    private final IDocumentViewCountService documentViewCountService;

    /**
     * 增加文档浏览次数
     *
     * @param documentId 文档ID
     * @return 最新的浏览次数
     */
    public Integer incrementViewCount(final Long documentId) {
        try {
            documentViewCountService.incrementViewCount(documentId);
            final Integer latestViewCount = documentViewCountService.getViewCount(documentId);
            log.debug("增加文档浏览次数成功, documentId={}, viewCount={}", documentId, latestViewCount);
            return latestViewCount;
        } catch (Exception e) {
            log.error("增加文档浏览次数失败, documentId={}", documentId, e);
            return null;
        }
    }

    /**
     * 获取文档浏览次数
     *
     * @param documentId 文档ID
     * @return 浏览次数
     */
    public Integer getViewCount(final Long documentId) {
        return documentViewCountService.getViewCount(documentId);
    }

    /**
     * 获取文档周浏览量
     *
     * @param documentId 文档ID
     * @return 周浏览量
     */
    public int getWeeklyViewCount(final Long documentId) {
        log.info("获取文档周浏览量, documentId={}", documentId);
        return documentViewCountService.getWeeklyViewCount(documentId);
    }

    /**
     * 获取文档总浏览量
     *
     * @param documentId 文档ID
     * @return 总浏览量
     */
    public int getTotalViewCount(final Long documentId) {
        final Integer viewCount = documentViewCountService.getViewCount(documentId);
        return viewCount != null ? viewCount : 0;
    }
}
