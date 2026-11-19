package com.promanage.service.impl;

import com.promanage.service.IEmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 邮件服务实现类
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements IEmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Value("${spring.application.name:ProManage}")
    private String applicationName;

    @Override
    @Async
    @SuppressWarnings("PMD.AvoidThrowingRawExceptionTypes") // PMD: 原始 RuntimeException 是有意透传给全局处理器的 500 兜底（换 BusinessException 会改变响应语义），附 cause 保留堆栈
    public void sendSimpleEmail(final String to, final String subject, final String content) {
        try {
            final SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(content);

            mailSender.send(message);
            log.info("发送简单邮件成功, to={}, subject={}", to, subject);
        } catch (Exception e) {
            log.error("发送简单邮件失败, to={}, subject={}", to, subject, e);
            throw new RuntimeException("邮件发送失败: " + e.getMessage(), e);
        }
    }

    @Override
    @Async
    @SuppressWarnings("PMD.AvoidThrowingRawExceptionTypes") // PMD: 原始 RuntimeException 是有意透传给全局处理器的 500 兜底（换 BusinessException 会改变响应语义），附 cause 保留堆栈
    public void sendHtmlEmail(final String to, final String subject, final String htmlContent) {
        try {
            final MimeMessage message = mailSender.createMimeMessage();
            final MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("发送HTML邮件成功, to={}, subject={}", to, subject);
        } catch (MessagingException e) {
            log.error("发送HTML邮件失败, to={}, subject={}", to, subject, e);
            throw new RuntimeException("邮件发送失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void sendPasswordResetCode(final String to, final String code) {
        final String subject = applicationName + " - 密码重置验证码";
        final String htmlContent = buildPasswordResetEmailHtml(code);
        sendHtmlEmail(to, subject, htmlContent);
    }

    @Override
    public void sendWelcomeEmail(final String to, final String username) {
        final String subject = "欢迎加入 " + applicationName;
        final String htmlContent = buildWelcomeEmailHtml(username);
        sendHtmlEmail(to, subject, htmlContent);
    }

    /**
     * 构建密码重置邮件HTML内容
     */
    private String buildPasswordResetEmailHtml(final String code) {
        final String safeApplicationName = escapeHtml(applicationName);
        final String safeCode = escapeHtml(code);
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <style>
                        body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
                        .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                        .header { background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); color: white; padding: 30px; text-align: center; border-radius: 10px 10px 0 0; }
                        .content { background: #f9f9f9; padding: 30px; border-radius: 0 0 10px 10px; }
                        .code-box { background: white; border: 2px dashed #667eea; border-radius: 8px; padding: 20px; text-align: center; margin: 20px 0; }
                        .code { font-size: 32px; font-weight: bold; color: #667eea; letter-spacing: 5px; }
                        .footer { text-align: center; color: #888; margin-top: 30px; font-size: 12px; }
                        .warning { color: #f56c6c; font-weight: bold; margin-top: 15px; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>${applicationName}</h1>
                            <p>密码重置验证码</p>
                        </div>
                        <div class="content">
                            <p>您好，</p>
                            <p>您正在进行密码重置操作，您的验证码为：</p>
                            <div class="code-box">
                                <div class="code">${code}</div>
                            </div>
                            <p>此验证码将在 <strong>5分钟</strong> 内有效，请尽快使用。</p>
                            <p class="warning">⚠️ 如果这不是您本人的操作，请忽略此邮件或立即联系管理员。</p>
                        </div>
                        <div class="footer">
                            <p>此邮件由系统自动发送，请勿直接回复。</p>
                            <p>&copy; 2025 ${applicationName}. All rights reserved.</p>
                        </div>
                    </div>
                </body>
                </html>
                """
                .replace("${applicationName}", safeApplicationName)
                .replace("${code}", safeCode);
    }

    /**
     * 构建欢迎邮件HTML内容
     */
    private String buildWelcomeEmailHtml(final String username) {
        final String safeApplicationName = escapeHtml(applicationName);
        final String safeUsername = escapeHtml(username);
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <style>
                        body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
                        .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                        .header { background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); color: white; padding: 30px; text-align: center; border-radius: 10px 10px 0 0; }
                        .content { background: #f9f9f9; padding: 30px; border-radius: 0 0 10px 10px; }
                        .button { display: inline-block; background: #667eea; color: white; padding: 12px 30px; text-decoration: none; border-radius: 5px; margin: 20px 0; }
                        .footer { text-align: center; color: #888; margin-top: 30px; font-size: 12px; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>欢迎加入 ${applicationName}</h1>
                        </div>
                        <div class="content">
                            <p>亲爱的 <strong>${username}</strong>，</p>
                            <p>欢迎加入 ${applicationName} 智能项目管理系统！</p>
                            <p>通过我们的平台，您可以：</p>
                            <ul>
                                <li>📋 统一知识库管理</li>
                                <li>🔄 智能变更管理</li>
                                <li>✅ 测试用例管理与复用</li>
                                <li>👥 高效团队协作</li>
                            </ul>
                            <p>现在开始您的项目管理之旅吧！</p>
                            <p style="text-align: center;">
                                <a href="#" class="button">立即登录</a>
                            </p>
                        </div>
                        <div class="footer">
                            <p>如有任何问题，请联系我们的技术支持团队。</p>
                            <p>&copy; 2025 ${applicationName}. All rights reserved.</p>
                        </div>
                    </div>
                </body>
                </html>
                """
                .replace("${applicationName}", safeApplicationName)
                .replace("${username}", safeUsername);
    }

    private String escapeHtml(final String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
