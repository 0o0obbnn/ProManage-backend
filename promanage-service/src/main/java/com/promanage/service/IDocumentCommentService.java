package com.promanage.service;

import com.promanage.service.entity.Comment;

public interface IDocumentCommentService {
    int countByDocumentId(Long documentId);
    Comment addComment(Long documentId, String content, Long userId);
    Comment getCommentById(Long commentId);
    void deleteComment(Long commentId, Long userId);
}


