package com.promanage.service.impl;

import com.promanage.service.dto.response.DocumentDetailDTO;
import com.promanage.service.dto.response.DocumentStatisticsDTO;
import com.promanage.service.dto.response.DocumentVersionDTO;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 文档应用服务实现类。
 * <p>
 * 作为文档领域的应用编排层，聚合文档主体、版本、收藏、评论与浏览统计，
 * 对外提供面向页面/接口的聚合 DTO，减少上层多次调用和重复拼装逻辑。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentApplicationServiceImpl implements IDocumentApplicationService {

    private final IDocumentService documentService;
    private final IDocumentVersionService documentVersionService; // Assuming this service exists or will be created
    private final IDocumentViewCountService documentViewCountService;
    private final IDocumentFavoriteService documentFavoriteService;
    private final IUserService userService;
    private final CommentMapper commentMapper; // Temporarily keep mapper, should be replaced by ICommentService

    @Override
    @Transactional(readOnly = true)
    public DocumentDetailDTO getDocumentDetails(final Long documentId) {
        log.info("Fetching full details for documentId={}", documentId);

        // 1. Get the core document entity
        // The getById method already performs the necessary permission checks
        final Document document = documentService.getById(documentId, SecurityUtils.getCurrentUserId().orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录")), true); // incrementView = true

        // 2. Start building the response DTO
        final DocumentDetailDTO response = DocumentDetailDTO.fromEntity(document);

        // 3. Batch fetch related data
        final List<DocumentVersion> versions = documentVersionService.listVersions(documentId, SecurityUtils.getCurrentUserId().orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录")));
        final int favoriteCount = documentFavoriteService.getFavoriteCount(documentId);
        final int commentCount = commentMapper.countByEntityTypeAndEntityId("DOCUMENT", documentId);
        final int weeklyViewCount = documentViewCountService.getWeeklyViewCount(documentId);

        // 4. Hydrate the DTO
        enrichWithVersions(response, versions);
        enrichWithStatistics(response, document, versions, favoriteCount, commentCount, weeklyViewCount);
        enrichWithUserInfo(response);

        log.info("Successfully assembled full details for documentId={}", documentId);
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentDetailDTO createDocument(final Long projectId, final com.promanage.service.dto.request.CreateDocumentRequest request) {
        log.info("Creating document via application service, projectId={}, title={}", projectId, request.getTitle());

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // Create the core document
        final Document createdDocument = documentService.createDocument(projectId, request, currentUserId);

        // Get full details for the response (re-use getDocumentDetails logic)
        return getDocumentDetails(createdDocument.getId());
    }

    private void enrichWithVersions(final DocumentDetailDTO response, final List<DocumentVersion> versions) {
        if (versions == null || versions.isEmpty()) {
            response.setVersions(Collections.emptyList());
            return;
        }

        final Set<Long> creatorIds = versions.stream()
                .map(DocumentVersion::getCreatorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        final Map<Long, User> userMap = userService.getByIds(new ArrayList<>(creatorIds));

        final List<DocumentVersionDTO> versionResponses = versions.stream().map(version -> {
            final User creator = userMap.get(version.getCreatorId());
            return DocumentVersionDTO.builder()
                    .id(version.getId())
                    .documentId(version.getDocumentId())
                    .version(version.getVersionNumber())
                    .changeLog(version.getChangeLog())
                    .creatorId(version.getCreatorId())
                    .creatorName(creator != null ? (creator.getRealName() != null ? creator.getRealName() : creator.getUsername()) : null)
                    .creatorAvatar(creator != null ? creator.getAvatar() : null)
                    .createTime(version.getCreateTime())
                    .isCurrent(version.getIsCurrent())
                    .build();
        }).collect(Collectors.toList());

        response.setVersions(versionResponses);
    }

    private void enrichWithStatistics(final DocumentDetailDTO response, final Document document, final List<DocumentVersion> versions, final int favoriteCount, final int commentCount, final int weeklyViewCount) {
        final DocumentStatisticsDTO statistics = DocumentStatisticsDTO.builder()
                .totalVersions(versions != null ? versions.size() : 0)
                .totalViews(document.getViewCount() != null ? document.getViewCount() : 0)
                .weekViews(weeklyViewCount)
                .favoriteCount(favoriteCount)
                .commentCount(commentCount)
                .build();
        response.setStatistics(statistics);
    }

    private void enrichWithUserInfo(final DocumentDetailDTO response) {
        if (response == null || response.getCreatorId() == null) {
            return;
        }
        final User creator = userService.getById(response.getCreatorId());
        if (creator != null) {
            response.setCreatorName(creator.getRealName() != null ? creator.getRealName() : creator.getUsername());
            response.setCreatorAvatar(creator.getAvatar());
        }
    }
}
