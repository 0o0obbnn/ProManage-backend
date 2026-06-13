package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentCommentService;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IUserService;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.IEmailService;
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
    private final IUserService userService;
    private final IWebSocketMessageService webSocketMessageService;
    private final IEmailService emailService;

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
        comment.setCommentType("NORMAL");
        comment.setStatus("PENDING");
        comment.setCreatorId(userId);
        comment.setUpdaterId(userId);
        commentMapper.insert(comment);
        processMentions(content, documentId, userId);
        return comment;
    }

    @Override
    @Transactional
    public Comment addAnnotation(Long documentId, String content, Long userId,
                                 String originalText, String suggestedText, String annotationAnchor) {
        documentPermissionService.validateDocumentAccess(documentId, userId);

        Comment comment = new Comment();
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
        processMentions(content, documentId, userId);
        return comment;
    }

    @Override
    @Transactional
    public Comment acceptAnnotation(Long commentId, Long userId) {
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "批注不存在");
        }
        if (!"SUGGESTION".equals(comment.getCommentType())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该评论不是批注建议类型");
        }
        if ("ACCEPTED".equals(comment.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该批注已被采纳");
        }

        Long documentId = comment.getEntityId();
        Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        // 权限校验：项目管理员或文档作者方可采纳
        boolean isProjectAdmin = documentPermissionService.hasProjectAdminPermission(document.getProjectId(), userId);
        boolean isDocAuthor = userId.equals(document.getCreatorId());
        if (!isProjectAdmin && !isDocAuthor) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权采纳批注，需为文档作者或项目管理员");
        }

        // 应用文本替换 (带 Anchor 支持)
        String newContent = documentModifierService.applyAnnotationWithAnchor(document,
                comment.getOriginalText(), comment.getSuggestedText(), comment.getAnnotationAnchor());

        // 更新文档内容（排除了 binary 格式）
        if (!isBinaryFormat(document)) {
            document.setContent(newContent);
            document.setUpdaterId(userId);
            documentMapper.updateById(document);
        }

        // 自动创建版本记录
        String changeLog = String.format("采纳批注 #%d：[%s] → [%s]",
                commentId,
                truncate(comment.getOriginalText(), 30),
                truncate(comment.getSuggestedText(), 30));
        documentVersionService.autoCreateVersion(documentId, changeLog, userId);

        // 更新批注状态为 ACCEPTED
        comment.setStatus("ACCEPTED");
        comment.setUpdaterId(userId);
        commentMapper.updateById(comment);

        log.info("批注已采纳, commentId={}, documentId={}", commentId, documentId);
        return comment;
    }

    @Override
    @Transactional
    public Comment undoAcceptAnnotation(Long commentId, Long userId) {
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "批注不存在");
        }
        if (!"ACCEPTED".equals(comment.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该批注尚未被采纳，无需撤销");
        }

        Long documentId = comment.getEntityId();
        Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        // 权限校验
        boolean isProjectAdmin = documentPermissionService.hasProjectAdminPermission(document.getProjectId(), userId);
        boolean isDocAuthor = userId.equals(document.getCreatorId());
        if (!isProjectAdmin && !isDocAuthor) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权撤销采纳，需为文档作者或项目管理员");
        }

        // 还原文本替换 (带 Anchor 支持)
        String restoredContent = documentModifierService.revertAnnotationWithAnchor(document,
                comment.getOriginalText(), comment.getSuggestedText(), comment.getAnnotationAnchor());

        // 更新文档内容（排除了 binary 格式）
        if (!isBinaryFormat(document)) {
            document.setContent(restoredContent);
            document.setUpdaterId(userId);
            documentMapper.updateById(document);
        }

        // 自动创建回滚版本记录
        String changeLog = String.format("撤销批注 #%d 采纳：[%s] ← [%s]",
                commentId,
                truncate(comment.getOriginalText(), 30),
                truncate(comment.getSuggestedText(), 30));
        documentVersionService.autoCreateVersion(documentId, changeLog, userId);

        // 将批注状态回归 PENDING
        comment.setStatus("PENDING");
        comment.setUpdaterId(userId);
        commentMapper.updateById(comment);

        log.info("已撤销批注采纳, commentId={}, documentId={}", commentId, documentId);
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

    @Override
    @Transactional(readOnly = true)
    public List<Comment> getCommentsByDocumentId(Long documentId) {
        return commentMapper.findByEntityTypeAndEntityId("DOCUMENT", documentId);
    }

    private boolean isBinaryFormat(Document document) {
        String fileUrl = document.getFileUrl();
        if (fileUrl == null) {
            return false;
        }
        return fileUrl.toLowerCase(java.util.Locale.ROOT).endsWith(".docx") 
            || fileUrl.toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx");
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "…";
    }

    private void processMentions(String content, Long documentId, Long authorId) {
        if (content == null || content.trim().isEmpty()) {
            return;
        }

        java.util.regex.Pattern MENTION_PATTERN = java.util.regex.Pattern.compile("\\B@([a-zA-Z0-9_-]{3,20})\\b");
        java.util.regex.Matcher matcher = MENTION_PATTERN.matcher(content);
        java.util.Set<String> usernames = new java.util.HashSet<>();
        while (matcher.find()) {
            usernames.add(matcher.group(1));
        }

        if (usernames.isEmpty()) {
            return;
        }

        com.promanage.common.entity.User author = userService.getById(authorId);
        String authorName = (author != null && author.getRealName() != null) ? author.getRealName() : "系统用户";

        Document doc = documentMapper.selectById(documentId);
        String docTitle = (doc != null) ? doc.getTitle() : "关联文档";

        for (String username : usernames) {
            try {
                com.promanage.common.entity.User user = userService.getByUsername(username);
                if (user == null || user.getId().equals(authorId)) {
                    continue; // 忽略不存在的用户或作者本人的自提及
                }

                String title = String.format("来自 %s 的提及", authorName);
                String notifyContent = String.format("在文档《%s》中提到了你: \"%s\"", docTitle, truncate(content, 50));
                
                // 1. 发送 WebSocket 实时通知
                webSocketMessageService.sendNotificationToUser(user.getId(), title, notifyContent, documentId, "comment");

                // 2. 发送异步邮件通知 (Async 委托)
                if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                    String emailSubject = String.format("来自 %s 的提及 - ProManage", authorName);
                    String emailBody = buildMentionEmailHtml(authorName, docTitle, content, documentId);
                    emailService.sendHtmlEmail(user.getEmail(), emailSubject, emailBody);
                }
            } catch (Exception e) {
                log.error("处理 @提及 通知失败, username={}, err={}", username, e.getMessage(), e);
            }
        }
    }

    private String buildMentionEmailHtml(String authorName, String docTitle, String commentContent, Long documentId) {
        String redirectUrl = "http://localhost:5173/documents/" + documentId;
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <style>
                        body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
                        .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                        .header { background: linear-gradient(135deg, #6366f1 0%, #4f46e5 100%); color: white; padding: 30px; text-align: center; border-radius: 10px 10px 0 0; }
                        .content { background: #f9f9f9; padding: 30px; border-radius: 0 0 10px 10px; border: 1px solid #e5e7eb; }
                        .quote-box { background: white; border-left: 4px solid #4f46e5; padding: 15px; margin: 20px 0; border-radius: 0 4px 4px 0; font-style: italic; }
                        .button { display: inline-block; background: #4f46e5; color: white; padding: 12px 30px; text-decoration: none; border-radius: 5px; margin: 20px 0; font-weight: bold; }
                        .footer { text-align: center; color: #888; margin-top: 30px; font-size: 12px; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>ProManage 协同通知</h1>
                        </div>
                        <div class="content">
                            <p>您好，</p>
                            <p>团队成员 <strong>${authorName}</strong> 在文档 <strong>《${docTitle}》</strong> 的讨论中提及了您：</p>
                            <div class="quote-box">
                                "${commentContent}"
                            </div>
                            <p>您可以点击下方按钮直接跳转到系统该文档的详情页进行协同回复：</p>
                            <p style="text-align: center;">
                                <a href="${redirectUrl}" class="button" style="color: white;">立即查看文档</a>
                            </p>
                        </div>
                        <div class="footer">
                            <p>此邮件由 ProManage 智能系统自动发送，请勿直接回复。</p>
                        </div>
                    </div>
                </body>
                </html>
                """
                .replace("${authorName}", authorName)
                .replace("${docTitle}", docTitle)
                .replace("${commentContent}", commentContent)
                .replace("${redirectUrl}", redirectUrl);
    }
}
