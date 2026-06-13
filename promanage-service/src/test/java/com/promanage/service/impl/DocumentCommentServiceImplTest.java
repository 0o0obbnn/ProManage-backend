package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentVersionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentCommentServiceImpl 单元测试")
class DocumentCommentServiceImplTest {

    @Mock
    private CommentMapper commentMapper;

    @Mock
    private DocumentPermissionService documentPermissionService;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private IDocumentVersionService documentVersionService;

    @Mock
    private DocumentModifierService documentModifierService;

    @InjectMocks
    private DocumentCommentServiceImpl documentCommentService;

    private static final Long DOCUMENT_ID = 1L;
    private static final Long COMMENT_ID = 10L;
    private static final Long USER_ID = 100L;
    private static final Long PROJECT_ID = 5L;

    private Comment testComment;
    private Document testDocument;

    @BeforeEach
    void setUp() {
        testComment = new Comment();
        testComment.setId(COMMENT_ID);
        testComment.setEntityType("DOCUMENT");
        testComment.setEntityId(DOCUMENT_ID);
        testComment.setContent("测试评论");
        testComment.setAuthorId(USER_ID);

        testDocument = new Document();
        testDocument.setId(DOCUMENT_ID);
        testDocument.setProjectId(PROJECT_ID);
        testDocument.setCreatorId(USER_ID);
    }

    @Test
    @DisplayName("拥有文档访问权限的用户成功添加评论")
    void shouldAddComment_whenUserHasAccess() {
        // Do nothing on validation (means access granted)
        doNothing().when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, USER_ID);
        when(commentMapper.insert(any(Comment.class))).thenReturn(1);

        Comment comment = documentCommentService.addComment(DOCUMENT_ID, "新评论内容", USER_ID);

        assertThat(comment).isNotNull();
        assertThat(comment.getContent()).isEqualTo("新评论内容");
        verify(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, USER_ID);
        verify(commentMapper).insert(any(Comment.class));
    }

    @Test
    @DisplayName("没有文档访问权限的用户添加评论被拦截")
    void shouldThrowException_whenAddCommentWithoutAccess() {
        doThrow(new BusinessException("无权访问此文档"))
                .when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, USER_ID);

        assertThatThrownBy(() -> documentCommentService.addComment(DOCUMENT_ID, "新评论内容", USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权访问此文档");

        verify(commentMapper, never()).insert(any(Comment.class));
    }

    @Test
    @DisplayName("评论作者本人删除评论成功")
    void shouldDeleteComment_whenUserIsAuthor() {
        when(commentMapper.selectById(COMMENT_ID)).thenReturn(testComment);
        doNothing().when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, USER_ID);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);

        documentCommentService.deleteComment(COMMENT_ID, USER_ID);

        verify(commentMapper).deleteById(COMMENT_ID);
    }

    @Test
    @DisplayName("项目管理员删除非自己写的评论成功")
    void shouldDeleteComment_whenUserIsProjectAdmin() {
        Long adminUserId = 999L;
        when(commentMapper.selectById(COMMENT_ID)).thenReturn(testComment); // 作者是 USER_ID(100L)
        doNothing().when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, adminUserId);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(documentPermissionService.hasProjectAdminPermission(PROJECT_ID, adminUserId)).thenReturn(true);

        documentCommentService.deleteComment(COMMENT_ID, adminUserId);

        verify(commentMapper).deleteById(COMMENT_ID);
    }

    @Test
    @DisplayName("既非作者也非管理员的普通成员删除评论被拦截")
    void shouldThrowException_whenDeleteCommentWithoutPermission() {
        Long otherUserId = 888L;
        when(commentMapper.selectById(COMMENT_ID)).thenReturn(testComment);
        doNothing().when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, otherUserId);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(documentPermissionService.hasProjectAdminPermission(PROJECT_ID, otherUserId)).thenReturn(false);

        assertThatThrownBy(() -> documentCommentService.deleteComment(COMMENT_ID, otherUserId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权删除此评论");

        verify(commentMapper, never()).deleteById(COMMENT_ID);
    }

    @Test
    @DisplayName("采纳Excel文档批注时调用applyAnnotationWithAnchor且不更新Content字段")
    void shouldAcceptExcelAnnotationWithoutUpdatingContent() {
        testDocument.setFileUrl("demo.xlsx");
        Comment annotationComment = new Comment();
        annotationComment.setId(COMMENT_ID);
        annotationComment.setEntityType("DOCUMENT");
        annotationComment.setEntityId(DOCUMENT_ID);
        annotationComment.setCommentType("SUGGESTION");
        annotationComment.setOriginalText("10.0");
        annotationComment.setSuggestedText("15.0");
        annotationComment.setAnnotationAnchor("Sheet1!A1");
        annotationComment.setStatus("PENDING");

        when(commentMapper.selectById(COMMENT_ID)).thenReturn(annotationComment);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(documentPermissionService.hasProjectAdminPermission(PROJECT_ID, USER_ID)).thenReturn(true);
        
        when(documentModifierService.applyAnnotationWithAnchor(eq(testDocument), eq("10.0"), eq("15.0"), eq("Sheet1!A1")))
                .thenReturn("demo.xlsx");

        documentCommentService.acceptAnnotation(COMMENT_ID, USER_ID);

        verify(documentModifierService).applyAnnotationWithAnchor(testDocument, "10.0", "15.0", "Sheet1!A1");
        verify(documentMapper, never()).updateById(any(Document.class)); // 验证不更新content字段
        assertThat(annotationComment.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    @DisplayName("撤销采纳Excel文档批注时调用revertAnnotationWithAnchor且不更新Content字段")
    void shouldUndoAcceptExcelAnnotationWithoutUpdatingContent() {
        testDocument.setFileUrl("demo.xlsx");
        Comment annotationComment = new Comment();
        annotationComment.setId(COMMENT_ID);
        annotationComment.setEntityType("DOCUMENT");
        annotationComment.setEntityId(DOCUMENT_ID);
        annotationComment.setCommentType("SUGGESTION");
        annotationComment.setOriginalText("10.0");
        annotationComment.setSuggestedText("15.0");
        annotationComment.setAnnotationAnchor("Sheet1!A1");
        annotationComment.setStatus("ACCEPTED");

        when(commentMapper.selectById(COMMENT_ID)).thenReturn(annotationComment);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(documentPermissionService.hasProjectAdminPermission(PROJECT_ID, USER_ID)).thenReturn(true);
        
        when(documentModifierService.revertAnnotationWithAnchor(eq(testDocument), eq("10.0"), eq("15.0"), eq("Sheet1!A1")))
                .thenReturn("demo.xlsx");

        documentCommentService.undoAcceptAnnotation(COMMENT_ID, USER_ID);

        verify(documentModifierService).revertAnnotationWithAnchor(testDocument, "10.0", "15.0", "Sheet1!A1");
        verify(documentMapper, never()).updateById(any(Document.class)); // 验证不更新content字段
        assertThat(annotationComment.getStatus()).isEqualTo("PENDING");
    }
}
