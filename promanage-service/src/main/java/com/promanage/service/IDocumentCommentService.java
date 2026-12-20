package com.promanage.service;

import com.promanage.service.entity.Comment;
import java.util.List;

public interface IDocumentCommentService {
    int countByDocumentId(Long documentId);
    Comment addComment(Long documentId, String content, Long userId);
    Comment getCommentById(Long commentId);
    void deleteComment(Long commentId, Long userId);
    List<Comment> getCommentsByDocumentId(Long documentId);

    /**
     * 新增划词批注 (SUGGESTION 类型评论)
     */
    Comment addAnnotation(Long documentId, String content, Long userId,
                          String originalText, String suggestedText, String annotationAnchor);

    /**
     * 采纳批注建议：将文档内容中 originalText 替换为 suggestedText，并生成新版本
     */
    Comment acceptAnnotation(Long commentId, Long userId);

    /**
     * 撤销最近一次采纳：回滚文档版本，并将批注状态还原为 PENDING
     */
    Comment undoAcceptAnnotation(Long commentId, Long userId);
}
