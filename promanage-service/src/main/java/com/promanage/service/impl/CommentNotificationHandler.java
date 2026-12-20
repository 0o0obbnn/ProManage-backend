package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IUserService;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.IEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommentNotificationHandler {

    private static final Pattern MENTION_PATTERN = Pattern.compile("\\B@([a-zA-Z0-9_-]{3,20})\\b");

    private final IUserService userService;
    private final IWebSocketMessageService webSocketMessageService;
    private final IEmailService emailService;
    private final DocumentMapper documentMapper;

    @Async("asyncTaskExecutor")
    public void processMentionsAsync(final String content, final Long documentId, final Long authorId) {
        if (content == null || content.isBlank()) {
            return;
        }

        final Matcher matcher = MENTION_PATTERN.matcher(content);
        final Set<String> usernames = new HashSet<>();
        while (matcher.find()) {
            usernames.add(matcher.group(1));
        }

        if (usernames.isEmpty()) {
            return;
        }

        final com.promanage.common.entity.User author = userService.getById(authorId);
        final String authorName = (author != null && author.getRealName() != null) ? author.getRealName() : "系统用户";

        final Document doc = documentMapper.selectById(documentId);
        final String docTitle = (doc != null) ? doc.getTitle() : "关联文档";

        // HTML escaping to prevent XSS / HTML Injection in Email Template
        final String safeAuthorName = HtmlUtils.htmlEscape(authorName);
        final String safeDocTitle = HtmlUtils.htmlEscape(docTitle);
        final String safeCommentContent = HtmlUtils.htmlEscape(content);

        for (final String username : usernames) {
            try {
                final com.promanage.common.entity.User user = userService.getByUsername(username);
                if (user == null || Objects.equals(user.getId(), authorId)) {
                    continue; // Filter out self-mentions or non-existent users
                }

                final String title = String.format("来自 %s 的提及", authorName);
                final String notifyContent = String.format("在文档《%s》中提到了你: \"%s\"", docTitle, truncate(content, 50));
                
                // 1. Send WebSocket notification
                webSocketMessageService.sendNotificationToUser(user.getId(), title, notifyContent, documentId, "comment");

                // 2. Send SMTP HTML email notification
                if (user.getEmail() != null && !user.getEmail().isBlank()) {
                    final String emailSubject = String.format("来自 %s 的提及 - ProManage", authorName);
                    final String emailBody = buildMentionEmailHtml(safeAuthorName, safeDocTitle, safeCommentContent, documentId);
                    emailService.sendHtmlEmail(user.getEmail(), emailSubject, emailBody);
                }
            } catch (Exception e) {
                log.error("处理 @提及 通知失败, username={}, err={}", username, e.getMessage(), e);
            }
        }
    }

    private String buildMentionEmailHtml(final String authorName, final String docTitle, final String commentContent, final Long documentId) {
        final String redirectUrl = "http://localhost:5173/documents/" + documentId;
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

    private String truncate(final String s, final int maxLen) {
        if (s == null) {
            return "";
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "…";
    }
}
