package com.promanage.service.impl;

import com.promanage.service.entity.Comment;
import com.promanage.service.mapper.CommentMapper;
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
    public void deleteComment(Long commentId) {
        commentMapper.deleteById(commentId);
    }
}
