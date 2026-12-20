package com.promanage.service.impl;

import com.promanage.common.entity.User;
import com.promanage.service.IEmailService;
import com.promanage.service.IUserService;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.DocumentMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CommentNotificationHandler 单元测试")
class CommentNotificationHandlerTest {

    @Mock
    private IUserService userService;

    @Mock
    private IWebSocketMessageService webSocketMessageService;

    @Mock
    private IEmailService emailService;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private CommentNotificationHandler handler;

    private static final Long DOCUMENT_ID = 1L;
    private static final Long AUTHOR_ID = 100L;
    private static final Long MENTIONED_USER_ID = 200L;

    private User author;
    private User mentionedUser;
    private Document document;

    @BeforeEach
    void setUp() {
        author = new User();
        author.setId(AUTHOR_ID);
        author.setRealName("张三");

        mentionedUser = new User();
        mentionedUser.setId(MENTIONED_USER_ID);
        mentionedUser.setEmail("bob@example.com");

        document = new Document();
        document.setId(DOCUMENT_ID);
        document.setTitle("测试文档");
    }

    @Test
    @DisplayName("内容为 null 时不调用任何通知服务")
    void shouldDoNothing_whenContentIsNull() {
        handler.processMentionsAsync(null, DOCUMENT_ID, AUTHOR_ID);

        verifyNoInteractions(userService, webSocketMessageService, emailService, documentMapper);
    }

    @Test
    @DisplayName("内容为空字符串时不调用任何通知服务")
    void shouldDoNothing_whenContentIsEmpty() {
        handler.processMentionsAsync("  ", DOCUMENT_ID, AUTHOR_ID);

        verifyNoInteractions(userService, webSocketMessageService, emailService, documentMapper);
    }

    @Test
    @DisplayName("内容没有 @提及 时不调用任何通知服务")
    void shouldDoNothing_whenNoMentionsInContent() {
        handler.processMentionsAsync("这是一条普通评论，没有提及任何人", DOCUMENT_ID, AUTHOR_ID);

        verifyNoInteractions(userService, webSocketMessageService, emailService, documentMapper);
    }

    @Test
    @DisplayName("提及已存在的非作者用户时发送 WebSocket 通知")
    void shouldSendWebSocketNotification_whenValidUserMentioned() {
        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("bob")).thenReturn(mentionedUser);
        when(webSocketMessageService.sendNotificationToUser(anyLong(), anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(true);

        handler.processMentionsAsync("请 @bob 确认一下", DOCUMENT_ID, AUTHOR_ID);

        verify(webSocketMessageService).sendNotificationToUser(
                eq(MENTIONED_USER_ID), anyString(), anyString(), eq(DOCUMENT_ID), eq("comment"));
    }

    @Test
    @DisplayName("提及用户有邮箱时发送 HTML 邮件")
    void shouldSendEmail_whenMentionedUserHasEmail() {
        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("bob")).thenReturn(mentionedUser);
        when(webSocketMessageService.sendNotificationToUser(anyLong(), anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(true);

        handler.processMentionsAsync("请 @bob 确认一下", DOCUMENT_ID, AUTHOR_ID);

        verify(emailService).sendHtmlEmail(eq("bob@example.com"), anyString(), anyString());
    }

    @Test
    @DisplayName("提及用户没有邮箱时不发送邮件")
    void shouldNotSendEmail_whenMentionedUserHasNoEmail() {
        mentionedUser.setEmail(null);
        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("bob")).thenReturn(mentionedUser);
        when(webSocketMessageService.sendNotificationToUser(anyLong(), anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(true);

        handler.processMentionsAsync("请 @bob 确认一下", DOCUMENT_ID, AUTHOR_ID);

        verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("自提及（作者提及自己）时不发送任何通知")
    void shouldNotSendNotification_whenAuthorMentionsThemselves() {
        // 设置 mentionedUser 与 author 是同一人
        mentionedUser.setId(AUTHOR_ID);
        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("self")).thenReturn(mentionedUser);

        handler.processMentionsAsync("我 @self 来跟进", DOCUMENT_ID, AUTHOR_ID);

        verify(webSocketMessageService, never()).sendNotificationToUser(anyLong(), anyString(), anyString(), anyLong(), anyString());
        verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("提及系统中不存在的用户名时不发送通知")
    void shouldNotSendNotification_whenMentionedUserDoesNotExist() {
        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("ghost")).thenReturn(null);

        handler.processMentionsAsync("请 @ghost 处理", DOCUMENT_ID, AUTHOR_ID);

        verify(webSocketMessageService, never()).sendNotificationToUser(anyLong(), anyString(), anyString(), anyLong(), anyString());
        verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("同一用户在评论中被提及多次，通知只发送一次")
    void shouldSendNotificationOnce_whenSameUserMentionedMultipleTimes() {
        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("bob")).thenReturn(mentionedUser);
        when(webSocketMessageService.sendNotificationToUser(anyLong(), anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(true);

        handler.processMentionsAsync("请 @bob 确认，另外 @bob 也请关注", DOCUMENT_ID, AUTHOR_ID);

        // 由于 Set 去重，每个用户名只处理一次
        verify(webSocketMessageService, times(1))
                .sendNotificationToUser(eq(MENTIONED_USER_ID), anyString(), anyString(), eq(DOCUMENT_ID), eq("comment"));
        verify(emailService, times(1)).sendHtmlEmail(eq("bob@example.com"), anyString(), anyString());
    }

    @Test
    @DisplayName("评论提及多个不同用户时各自发送独立通知")
    void shouldSendNotification_toEachUniqueMentionedUser() {
        User alice = new User();
        alice.setId(300L);
        alice.setEmail("alice@example.com");

        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("bob")).thenReturn(mentionedUser);
        when(userService.getByUsername("alice")).thenReturn(alice);
        when(webSocketMessageService.sendNotificationToUser(anyLong(), anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(true);

        handler.processMentionsAsync("请 @bob 和 @alice 一起确认", DOCUMENT_ID, AUTHOR_ID);

        verify(webSocketMessageService).sendNotificationToUser(eq(MENTIONED_USER_ID), anyString(), anyString(), eq(DOCUMENT_ID), eq("comment"));
        verify(webSocketMessageService).sendNotificationToUser(eq(300L), anyString(), anyString(), eq(DOCUMENT_ID), eq("comment"));
        verify(emailService).sendHtmlEmail(eq("bob@example.com"), anyString(), anyString());
        verify(emailService).sendHtmlEmail(eq("alice@example.com"), anyString(), anyString());
    }

    @Test
    @DisplayName("处理单个用户通知异常时不影响其他用户的通知发送")
    void shouldContinueProcessing_whenOneUserNotificationFails() {
        User alice = new User();
        alice.setId(300L);
        alice.setEmail("alice@example.com");

        when(userService.getById(AUTHOR_ID)).thenReturn(author);
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(document);
        when(userService.getByUsername("bob")).thenReturn(mentionedUser);
        when(userService.getByUsername("alice")).thenReturn(alice);
        // bob 的 WS 通知抛出异常
        when(webSocketMessageService.sendNotificationToUser(eq(MENTIONED_USER_ID), anyString(), anyString(), anyLong(), anyString()))
                .thenThrow(new RuntimeException("WS 连接超时"));
        when(webSocketMessageService.sendNotificationToUser(eq(300L), anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(true);

        // 不应抛出异常
        handler.processMentionsAsync("请 @bob 和 @alice 一起确认", DOCUMENT_ID, AUTHOR_ID);

        // alice 仍能收到通知
        verify(webSocketMessageService).sendNotificationToUser(eq(300L), anyString(), anyString(), eq(DOCUMENT_ID), eq("comment"));
        verify(emailService).sendHtmlEmail(eq("alice@example.com"), anyString(), anyString());
    }
}
