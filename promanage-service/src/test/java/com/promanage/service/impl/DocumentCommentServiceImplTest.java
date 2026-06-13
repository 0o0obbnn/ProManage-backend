package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IUserService;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.IEmailService;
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

    @Mock
    private IUserService userService;

    @Mock
    private IWebSocketMessageService webSocketMessageService;

    @Mock
    private IEmailService emailService;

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
        verify(documentVersionService).autoCreateVersion(eq(DOCUMENT_ID), anyString(), eq(USER_ID));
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
        verify(documentVersionService).autoCreateVersion(eq(DOCUMENT_ID), anyString(), eq(USER_ID));
        assertThat(annotationComment.getStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("采纳Markdown文档批注时调用applyAnnotationWithAnchor且更新Content字段")
    void shouldAcceptMarkdownAnnotationAndUpdateContent() {
        testDocument.setFileUrl("demo.md");
        Comment annotationComment = new Comment();
        annotationComment.setId(COMMENT_ID);
        annotationComment.setEntityType("DOCUMENT");
        annotationComment.setEntityId(DOCUMENT_ID);
        annotationComment.setCommentType("SUGGESTION");
        annotationComment.setOriginalText("old text");
        annotationComment.setSuggestedText("new text");
        annotationComment.setAnnotationAnchor("anchor-1");
        annotationComment.setStatus("PENDING");

        when(commentMapper.selectById(COMMENT_ID)).thenReturn(annotationComment);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(documentPermissionService.hasProjectAdminPermission(PROJECT_ID, USER_ID)).thenReturn(true);
        
        when(documentModifierService.applyAnnotationWithAnchor(eq(testDocument), eq("old text"), eq("new text"), eq("anchor-1")))
                .thenReturn("new document content");

        documentCommentService.acceptAnnotation(COMMENT_ID, USER_ID);

        verify(documentModifierService).applyAnnotationWithAnchor(testDocument, "old text", "new text", "anchor-1");
        verify(documentMapper).updateById(testDocument); // 验证更新了content字段
        verify(documentVersionService).autoCreateVersion(eq(DOCUMENT_ID), anyString(), eq(USER_ID));
        assertThat(annotationComment.getStatus()).isEqualTo("ACCEPTED");
        assertThat(testDocument.getContent()).isEqualTo("new document content");
    }

    @Test
    @DisplayName("非文档作者也非项目管理员采纳批注被拦截抛出FORBIDDEN异常")
    void shouldThrowException_whenUserIsUnauthorizedToAccept() {
        Long unauthorizedUserId = 999L;
        // The creator is USER_ID, so unauthorizedUserId is not the creator
        testDocument.setCreatorId(USER_ID); 
        
        Comment annotationComment = new Comment();
        annotationComment.setId(COMMENT_ID);
        annotationComment.setEntityType("DOCUMENT");
        annotationComment.setEntityId(DOCUMENT_ID);
        annotationComment.setCommentType("SUGGESTION");
        annotationComment.setStatus("PENDING");

        when(commentMapper.selectById(COMMENT_ID)).thenReturn(annotationComment);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(documentPermissionService.hasProjectAdminPermission(PROJECT_ID, unauthorizedUserId)).thenReturn(false);

        assertThatThrownBy(() -> documentCommentService.acceptAnnotation(COMMENT_ID, unauthorizedUserId))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode());
                })
                .hasMessageContaining("无权采纳批注");

        verify(documentModifierService, never()).applyAnnotationWithAnchor(any(Document.class), any(), any(), any());
        verify(documentMapper, never()).updateById(any(Document.class));
        verify(documentVersionService, never()).autoCreateVersion(any(), any(), any());
    }

    @Test
    @DisplayName("发表评论时包含@username能成功匹配用户并发送多通道实时通知")
    void shouldSendNotifications_whenCommentContainsMention() {
        doNothing().when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, USER_ID);
        
        com.promanage.common.entity.User mentionedUser = new com.promanage.common.entity.User();
        mentionedUser.setId(200L);
        mentionedUser.setUsername("testuser");
        mentionedUser.setEmail("testuser@promanage.com");
        mentionedUser.setRealName("测试用户");

        com.promanage.common.entity.User authorUser = new com.promanage.common.entity.User();
        authorUser.setId(USER_ID);
        authorUser.setRealName("系统管理员");

        when(userService.getByUsername("testuser")).thenReturn(mentionedUser);
        when(userService.getById(USER_ID)).thenReturn(authorUser);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        
        // 设置文档名称
        testDocument.setTitle("测试文档");

        when(commentMapper.insert(any(Comment.class))).thenReturn(1);

        Comment comment = documentCommentService.addComment(DOCUMENT_ID, "收到，请 @testuser 确认处理", USER_ID);

        assertThat(comment).isNotNull();
        // 验证调用了 WebSocket 通知
        verify(webSocketMessageService).sendNotificationToUser(
                eq(200L), 
                eq("来自 系统管理员 的提及"), 
                contains("在文档《测试文档》中提到了你"), 
                eq(DOCUMENT_ID), 
                eq("comment")
        );
        // 验证触发了邮件发送
        verify(emailService).sendHtmlEmail(
                eq("testuser@promanage.com"), 
                contains("来自 系统管理员 的提及"), 
                anyString()
        );
    }

    @Test
    @DisplayName("用户自己提及自己时不发送通知")
    void shouldNotSendNotification_whenUserMentionsThemselves() {
        doNothing().when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, USER_ID);

        com.promanage.common.entity.User authorUser = new com.promanage.common.entity.User();
        authorUser.setId(USER_ID);
        authorUser.setUsername("testuser");
        authorUser.setRealName("系统管理员");

        when(userService.getByUsername("testuser")).thenReturn(authorUser);
        when(userService.getById(USER_ID)).thenReturn(authorUser);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        testDocument.setTitle("测试文档");

        when(commentMapper.insert(any(Comment.class))).thenReturn(1);

        Comment comment = documentCommentService.addComment(DOCUMENT_ID, "收到，我会自己跟进 @testuser", USER_ID);

        assertThat(comment).isNotNull();
        verify(webSocketMessageService, never()).sendNotificationToUser(
                any(),
                any(),
                any(),
                any(),
                any()
        );
        verify(emailService, never()).sendHtmlEmail(
                any(),
                any(),
                any()
        );
    }

    @Test
    @DisplayName("单条评论中提及同一用户多次仅发送一次通知")
    void shouldSendSingleNotification_whenUserIsMentionedMultipleTimes() {
        doNothing().when(documentPermissionService).validateDocumentAccess(DOCUMENT_ID, USER_ID);

        com.promanage.common.entity.User mentionedUser = new com.promanage.common.entity.User();
        mentionedUser.setId(200L);
        mentionedUser.setUsername("testuser");
        mentionedUser.setEmail("testuser@promanage.com");
        mentionedUser.setRealName("测试用户");

        com.promanage.common.entity.User authorUser = new com.promanage.common.entity.User();
        authorUser.setId(USER_ID);
        authorUser.setRealName("系统管理员");

        when(userService.getByUsername("testuser")).thenReturn(mentionedUser);
        when(userService.getById(USER_ID)).thenReturn(authorUser);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        testDocument.setTitle("测试文档");

        when(commentMapper.insert(any(Comment.class))).thenReturn(1);

        Comment comment = documentCommentService.addComment(DOCUMENT_ID, "需要 @testuser 确认以及请 @testuser 特别关注", USER_ID);

        assertThat(comment).isNotNull();
        verify(webSocketMessageService, times(1)).sendNotificationToUser(
                eq(200L), 
                eq("来自 系统管理员 的提及"), 
                contains("在文档《测试文档》中提到了你"), 
                eq(DOCUMENT_ID), 
                eq("comment")
        );
        verify(emailService, times(1)).sendHtmlEmail(
                eq("testuser@promanage.com"), 
                contains("来自 系统管理员 的提及"), 
                anyString()
        );
    }
}
