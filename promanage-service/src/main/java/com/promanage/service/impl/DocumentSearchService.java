package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.enums.DocumentStatus;
import com.promanage.common.result.PageResult;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Tag;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.mapper.TagMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档搜索服务。
 * <p>
 * 负责文档的查询、搜索和筛选功能，包括：
 * <ul>
 *   <li>关键词搜索</li>
 *   <li>高级条件搜索</li>
 *   <li>项目文档列表查询</li>
 *   <li>创建者文档查询</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentSearchService {

    private final DocumentMapper documentMapper;
    private final TagMapper tagMapper;
    private final DocumentTagMapper documentTagMapper;

    /**
     * 分页查询文档列表
     */
    public PageResult<Document> listDocuments(final Integer page, final Integer pageSize, final String keyword,
                                               final Long projectId, final String type, final Integer status) {
        log.info("分页查询文档列表, page={}, pageSize={}, keyword={}, projectId={}, type={}, status={}",
                page, pageSize, keyword, projectId, type, status);

        final Page<Document> pageParam = new Page<>(page, pageSize);

        final LambdaQueryWrapper<Document> queryWrapper = new LambdaQueryWrapper<>();

        if (projectId != null) {
            queryWrapper.eq(Document::getProjectId, projectId);
        }
        if (StringUtils.isNotBlank(type)) {
            queryWrapper.eq(Document::getType, type);
        }
        if (status != null) {
            queryWrapper.eq(Document::getStatus, status);
        }
        if (StringUtils.isNotBlank(keyword)) {
            queryWrapper.and(w -> w
                    .like(Document::getTitle, keyword)
                    .or().like(Document::getContent, keyword)
                    .or().like(Document::getSummary, keyword)
            );
        }
        queryWrapper.orderByDesc(Document::getUpdateTime);

        final IPage<Document> result = documentMapper.selectPage(pageParam, queryWrapper);

        log.info("查询文档列表成功, total={}", result.getTotal());
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    /**
     * 关键词搜索文档
     */
    public List<Document> searchByKeyword(final String keyword) {
        log.info("搜索文档, keyword={}", keyword);

        if (StringUtils.isBlank(keyword)) {
            return List.of();
        }

        return documentMapper.searchByKeyword(keyword);
    }

    /**
     * 高级搜索文档
     */
    public PageResult<Document> searchDocuments(final DocumentSearchRequest request) {
        log.info("高级搜索文档, page={}, pageSize={}, projectId={}, status={}, keyword={}, folderId={}, creatorId={}, type={}, categoryId={}, tags={}, startTime={}, endTime={}",
                request.getPage(), request.getPageSize(), request.getProjectId(), request.getStatus(),
                request.getKeyword(), request.getFolderId(), request.getCreatorId(), request.getType(),
                request.getCategoryId(), request.getTags(), request.getStartTime(), request.getEndTime());

        final Page<Document> pageParam = new Page<>(request.getPage(), request.getPageSize());

        final LambdaQueryWrapper<Document> queryWrapper = new LambdaQueryWrapper<>();

        if (request.getProjectId() != null) {
            queryWrapper.eq(Document::getProjectId, request.getProjectId());
        }

        if (StringUtils.isNotBlank(request.getStatus())) {
            final Integer statusCode = DocumentStatus.toCode(request.getStatus());
            if (statusCode != null) {
                queryWrapper.eq(Document::getStatus, statusCode);
            } else {
                log.warn("忽略未知的文档状态: {}", request.getStatus());
            }
        }

        if (request.getFolderId() != null) {
            queryWrapper.eq(Document::getFolderId, request.getFolderId());
        }

        if (request.getCreatorId() != null) {
            queryWrapper.eq(Document::getCreatorId, request.getCreatorId());
        }

        if (StringUtils.isNotBlank(request.getType())) {
            queryWrapper.eq(Document::getType, request.getType());
        }
        if (request.getCategoryId() != null) {
            queryWrapper.eq(Document::getCategoryId, request.getCategoryId());
        }

        if (request.getStartTime() != null) {
            queryWrapper.ge(Document::getCreateTime, request.getStartTime());
        }
        if (request.getEndTime() != null) {
            queryWrapper.le(Document::getCreateTime, request.getEndTime());
        }
        if (StringUtils.isNotBlank(request.getTags())) {
            final List<String> tagNames = Arrays.stream(request.getTags().split(","))
                    .map(String::trim)
                    .filter(StringUtils::isNotBlank)
                    .distinct()
                    .toList();

            List<Long> matchedDocumentIds = null;
            for (final String tagName : tagNames) {
                final Tag tag = tagMapper.findByName(tagName, request.getProjectId());
                if (tag == null) {
                    continue;
                }
                final List<Long> docIds = documentTagMapper.findDocumentIdsByTagId(tag.getId());
                if (matchedDocumentIds == null) {
                    matchedDocumentIds = new ArrayList<>(docIds);
                } else {
                    matchedDocumentIds.retainAll(docIds);
                }
            }

            if (matchedDocumentIds != null && !matchedDocumentIds.isEmpty()) {
                queryWrapper.in(Document::getId, matchedDocumentIds);
            } else if (matchedDocumentIds != null) {
                // Tags were specified but no documents matched any tag
                queryWrapper.in(Document::getId, List.of(-1L));
            }
        }

        if (StringUtils.isNotBlank(request.getKeyword())) {
            queryWrapper.and(wrapper -> wrapper
                    .like(Document::getTitle, request.getKeyword())
                    .or()
                    .like(Document::getContent, request.getKeyword())
                    .or()
                    .like(Document::getSummary, request.getKeyword())
            );
        }

        queryWrapper.orderByDesc(Document::getUpdateTime);

        final IPage<Document> result = documentMapper.selectPage(pageParam, queryWrapper);

        log.info("高级搜索文档成功, total={}", result.getTotal());

        return PageResult.of(
                result.getRecords(),
                result.getTotal(),
                (int) result.getCurrent(),
                (int) result.getSize()
        );
    }

    /**
     * 查询所有文档列表（带筛选）
     */
    public PageResult<Document> listAllDocuments(final Integer page, final Integer pageSize,
                                                  final Long projectId, final String status, final String keyword) {
        log.info("查询所有文档列表, page={}, pageSize={}, projectId={}, status={}, keyword={}",
                page, pageSize, projectId, status, keyword);

        final LambdaQueryWrapper<Document> queryWrapper = new LambdaQueryWrapper<>();

        if (projectId != null) {
            queryWrapper.eq(Document::getProjectId, projectId);
        }

        if (StringUtils.isNotBlank(status)) {
            final Integer statusValue = DocumentStatus.toCode(status);
            if (statusValue != null) {
                queryWrapper.eq(Document::getStatus, statusValue);
            } else {
                log.warn("无效的状态值: {}", status);
            }
        }

        if (StringUtils.isNotBlank(keyword)) {
            queryWrapper.and(wrapper -> wrapper
                    .like(Document::getTitle, keyword)
                    .or()
                    .like(Document::getSummary, keyword)
            );
        }

        queryWrapper.orderByDesc(Document::getUpdateTime);

        final Page<Document> pageRequest = new Page<>(page, pageSize);
        final IPage<Document> pageResult = documentMapper.selectPage(pageRequest, queryWrapper);

        log.info("查询所有文档列表成功, total={}", pageResult.getTotal());

        return PageResult.of(
                pageResult.getRecords(),
                pageResult.getTotal(),
                (int) pageRequest.getCurrent(),
                (int) pageRequest.getSize()
        );
    }

    /**
     * 查询项目的所有文档
     */
    public List<Document> listByProject(final Long projectId) {
        log.info("查询项目的所有文档, projectId={}", projectId);

        if (projectId == null) {
            throw new IllegalArgumentException("项目ID不能为空");
        }

        return documentMapper.findByProjectId(projectId);
    }

    /**
     * 分页查询项目文档
     */
    public PageResult<Document> listByProject(final Long projectId, final Integer page, final Integer pageSize) {
        log.info("分页查询项目文档, projectId={}, page={}, pageSize={}", projectId, page, pageSize);

        if (projectId == null) {
            throw new IllegalArgumentException("项目ID不能为空");
        }

        final Page<Document> pageParam = new Page<>(page != null ? page : 1, pageSize != null ? pageSize : 20);

        final LambdaQueryWrapper<Document> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Document::getProjectId, projectId);
        queryWrapper.orderByDesc(Document::getUpdateTime);

        final IPage<Document> result = documentMapper.selectPage(pageParam, queryWrapper);

        return PageResult.of(result.getRecords(), result.getTotal(), (int) pageParam.getCurrent(), (int) pageParam.getSize());
    }

    /**
     * 查询用户创建的文档
     */
    public List<Document> listByCreator(final Long creatorId) {
        log.info("查询用户创建的文档, creatorId={}", creatorId);

        if (creatorId == null) {
            throw new IllegalArgumentException("创建人ID不能为空");
        }

        return documentMapper.findByCreatorId(creatorId);
    }

    /**
     * 统计项目文档数量
     */
    public int countByProject(final Long projectId) {
        if (projectId == null) {
            return 0;
        }

        return documentMapper.countByProjectId(projectId);
    }

    /**
     * 统计用户创建的文档数量
     */
    public int countByCreator(final Long creatorId) {
        if (creatorId == null) {
            return 0;
        }

        return documentMapper.countByCreatorId(creatorId);
    }
}
