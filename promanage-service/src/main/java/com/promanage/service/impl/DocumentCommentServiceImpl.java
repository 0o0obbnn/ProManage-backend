package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentCommentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentCommentServiceImpl implements IDocumentCommentService {

    private final CommentMapper commentMapper;
    private final DocumentPermissionService documentPermissionService;
    private final DocumentMapper documentMapper;

    @Override
    @Transactional(readOnly = true)
    public int countByDocumentId(Long documentId) {
        try {
            return commentMapper.countByEntityTypeAndEntityId("DOCUMENT", documentId);
        } catch (Exception e) {
            log.error("统计评论数失败, documentId={}", documentId, e);
            return 0;
        }
    }

    @Override
    @Transactional
    public Comment addComment(Long documentId, String content, Long userId) {
        // BOLA防范：校验用户对文档的可访问性
        documentPermissionService.validateDocumentAccess(documentId, userId);

        Comment comment = new Comment();
        comment.setEntityType("DOCUMENT");
        comment.setEntityId(documentId);
        comment.setContent(content);
        comment.setContentType("text/plain");
        comment.setIsInternal(false);
        comment.setAuthorId(userId);
        comment.setCreatorId(userId);
        comment.setUpdaterId(userId);
        commentMapper.insert(comment);
        return comment;
    }

    @Override
    @Transactional(readOnly = true)
    public Comment getCommentById(Long commentId) {
        return commentMapper.selectById(commentId);
    }

    @Override
    @Transactional
    public void deleteComment(Long commentId, Long userId) {
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评论不存在");
        }

        if ("DOCUMENT".equals(comment.getEntityType())) {
            Long documentId = comment.getEntityId();
            // 1. 验证用户对该文档有读取/访问权限
            documentPermissionService.validateDocumentAccess(documentId, userId);

            // 2. 验证用户为评论作者或项目管理员
            Document document = documentMapper.selectById(documentId);
            if (document == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
            }

            boolean isAuthor = userId.equals(comment.getAuthorId());
            boolean isProjectAdmin = documentPermissionService.hasProjectAdminPermission(document.getProjectId(), userId);

            if (!isAuthor && !isProjectAdmin) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权删除此评论");
            }
        } else {
            // 防御性拦截：其他类型评论的删除仅能由作者本人发起
            if (!userId.equals(comment.getAuthorId())) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权删除此评论");
            }
        }

        commentMapper.deleteById(commentId);
    }
}
