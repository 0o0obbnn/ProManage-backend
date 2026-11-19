package com.promanage.service.impl;

import java.util.Locale;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentCommentService;
import com.promanage.service.IDocumentVersionService;

import java.util.List;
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
    private final IDocumentVersionService documentVersionService;
    private final DocumentModifierService documentModifierService;
    private final CommentNotificationHandler commentNotificationHandler;

    @Override
    @Transactional(readOnly = true)
    public int countByDocumentId(final Long documentId) {
        try {
            return commentMapper.countByEntityTypeAndEntityId("DOCUMENT", documentId);
        } catch (Exception e) {
            log.error("统计评论数失败, documentId={}", documentId, e);
            return 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Comment addComment(final Long documentId, final String content, final Long userId) {
        // BOLA防范：校验用户对文档的可访问性
        documentPermissionService.validateDocumentAccess(documentId, userId);

        final Comment comment = new Comment();
        comment.setEntityType("DOCUMENT");
        comment.setEntityId(documentId);
        comment.setContent(content);
        comment.setContentType("text/plain");
        comment.setIsInternal(false);
        comment.setAuthorId(userId);
        comment.setCommentType("NORMAL");
        comment.setStatus("PENDING");
        comment.setCreatorId(userId);
        comment.setUpdaterId(userId);
        commentMapper.insert(comment);
        commentNotificationHandler.processMentionsAsync(content, documentId, userId);
        return comment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Comment addAnnotation(final Long documentId, final String content, final Long userId,
                                 final String originalText, final String suggestedText, final String annotationAnchor) {
        documentPermissionService.validateDocumentAccess(documentId, userId);

        final Comment comment = new Comment();
        comment.setEntityType("DOCUMENT");
        comment.setEntityId(documentId);
        comment.setContent(content != null ? content : "");
        comment.setContentType("text/plain");
        comment.setIsInternal(false);
        comment.setAuthorId(userId);
        comment.setCommentType("SUGGESTION");
        comment.setOriginalText(originalText);
        comment.setSuggestedText(suggestedText);
        comment.setAnnotationAnchor(annotationAnchor);
        comment.setStatus("PENDING");
        comment.setCreatorId(userId);
        comment.setUpdaterId(userId);
        commentMapper.insert(comment);
        log.info("新增批注建议, documentId={}, commentId={}, anchor={}", documentId, comment.getId(), annotationAnchor);
        commentNotificationHandler.processMentionsAsync(content, documentId, userId);
        return comment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Comment acceptAnnotation(final Long commentId, final Long userId) {
        final Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "批注不存在");
        }
        if (!"SUGGESTION".equals(comment.getCommentType())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该评论不是批注建议类型");
        }
        if ("ACCEPTED".equals(comment.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该批注已被采纳");
        }

        final Long documentId = comment.getEntityId();
        final Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        // 权限校验：项目管理员或文档作者方可采纳
        final boolean isProjectAdmin = documentPermissionService.hasProjectAdminPermission(document.getProjectId(), userId);
        final boolean isDocAuthor = userId.equals(document.getCreatorId());
        if (!isProjectAdmin && !isDocAuthor) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权采纳批注，需为文档作者或项目管理员");
        }

        // 应用文本替换 (带 Anchor 支持)
        final String newContent = documentModifierService.applyAnnotationWithAnchor(document,
                comment.getOriginalText(), comment.getSuggestedText(), comment.getAnnotationAnchor());

        // 更新文档内容（排除了 binary 格式）
        if (!isBinaryFormat(document)) {
            final Document updateDoc = new Document();
            updateDoc.setId(document.getId());
            updateDoc.setContent(newContent);
            updateDoc.setUpdaterId(userId);
            documentMapper.updateById(updateDoc);
        }

        // 自动创建版本记录
        final String changeLog = String.format("采纳批注 #%d：[%s] → [%s]",
                commentId,
                truncate(comment.getOriginalText(), 30),
                truncate(comment.getSuggestedText(), 30));
        documentVersionService.autoCreateVersion(documentId, changeLog, userId);

        // 更新批注状态为 ACCEPTED
        final Comment updateComment = new Comment();
        updateComment.setId(comment.getId());
        updateComment.setStatus("ACCEPTED");
        updateComment.setUpdaterId(userId);
        commentMapper.updateById(updateComment);

        log.info("批注已采纳, commentId={}, documentId={}", commentId, documentId);

        // 返回复制的实体以遵循不可变性原则，避免修改已缓存或返回的实体对象
        final Comment resultComment = new Comment();
        org.springframework.beans.BeanUtils.copyProperties(comment, resultComment);
        resultComment.setStatus("ACCEPTED");
        resultComment.setUpdaterId(userId);
        return resultComment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Comment undoAcceptAnnotation(final Long commentId, final Long userId) {
        final Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "批注不存在");
        }
        if (!"ACCEPTED".equals(comment.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该批注尚未被采纳，无需撤销");
        }

        final Long documentId = comment.getEntityId();
        final Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        // 权限校验
        final boolean isProjectAdmin = documentPermissionService.hasProjectAdminPermission(document.getProjectId(), userId);
        final boolean isDocAuthor = userId.equals(document.getCreatorId());
        if (!isProjectAdmin && !isDocAuthor) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权撤销采纳，需为文档作者或项目管理员");
        }

        // 还原文本替换 (带 Anchor 支持)
        final String restoredContent = documentModifierService.revertAnnotationWithAnchor(document,
                comment.getOriginalText(), comment.getSuggestedText(), comment.getAnnotationAnchor());

        // 更新文档内容（排除了 binary 格式）
        if (!isBinaryFormat(document)) {
            final Document updateDoc = new Document();
            updateDoc.setId(document.getId());
            updateDoc.setContent(restoredContent);
            updateDoc.setUpdaterId(userId);
            documentMapper.updateById(updateDoc);
        }

        // 自动创建回滚版本记录
        final String changeLog = String.format("撤销批注 #%d 采纳：[%s] ← [%s]",
                commentId,
                truncate(comment.getOriginalText(), 30),
                truncate(comment.getSuggestedText(), 30));
        documentVersionService.autoCreateVersion(documentId, changeLog, userId);

        // 将批注状态回归 PENDING
        final Comment updateComment = new Comment();
        updateComment.setId(comment.getId());
        updateComment.setStatus("PENDING");
        updateComment.setUpdaterId(userId);
        commentMapper.updateById(updateComment);

        log.info("已撤销批注采纳, commentId={}, documentId={}", commentId, documentId);

        // 返回复制的实体以遵循不可变性原则，避免修改已缓存或返回的实体对象
        final Comment resultComment = new Comment();
        org.springframework.beans.BeanUtils.copyProperties(comment, resultComment);
        resultComment.setStatus("PENDING");
        resultComment.setUpdaterId(userId);
        return resultComment;
    }

    @Override
    @Transactional(readOnly = true)
    public Comment getCommentById(final Long commentId) {
        return commentMapper.selectById(commentId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(final Long commentId, final Long userId) {
        final Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评论不存在");
        }

        if ("DOCUMENT".equals(comment.getEntityType())) {
            final Long documentId = comment.getEntityId();
            // 1. 验证用户对该文档有读取/访问权限
            documentPermissionService.validateDocumentAccess(documentId, userId);

            // 2. 验证用户为评论作者或项目管理员
            final Document document = documentMapper.selectById(documentId);
            if (document == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
            }

            final boolean isAuthor = userId.equals(comment.getAuthorId());
            final boolean isProjectAdmin = documentPermissionService.hasProjectAdminPermission(document.getProjectId(), userId);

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

    @Override
    @Transactional(readOnly = true)
    public List<Comment> getCommentsByDocumentId(final Long documentId) {
        return commentMapper.findByEntityTypeAndEntityId("DOCUMENT", documentId);
    }

    private boolean isBinaryFormat(final Document document) {
        final String fileUrl = document.getFileUrl();
        if (fileUrl == null) {
            return false;
        }
        return fileUrl.toLowerCase(java.util.Locale.ROOT).endsWith(".docx") 
            || fileUrl.toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx");
    }

    private String truncate(final String s, final int maxLen) {
        if (s == null) {
            return "";
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "…";
    }


}
