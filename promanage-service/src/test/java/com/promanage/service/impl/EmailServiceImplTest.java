package com.promanage.service.impl;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EmailServiceImpl unit tests")
class EmailServiceImplTest {

    @Mock
    private JavaMailSender mailSender;

    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailServiceImpl(mailSender);
        ReflectionTestUtils.setField(emailService, "fromEmail", "noreply@promanage.local");
        ReflectionTestUtils.setField(emailService, "applicationName", "ProManage 100% #1");
    }

    @Test
    @DisplayName("sendWelcomeEmail handles percent/hash CSS and escapes username")
    void sendWelcomeEmail_specialCharacters_doesNotThrowAndEscapesHtml() {
        MimeMessage message = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);

        assertThatCode(() -> emailService.sendWelcomeEmail("user@example.com", "Ada <admin>&\"'"))
                .doesNotThrowAnyException();

        String html = ReflectionTestUtils.invokeMethod(emailService, "buildWelcomeEmailHtml", "Ada <admin>&\"'");
        assertThat(html)
                .contains("ProManage 100% #1")
                .contains("Ada &lt;admin&gt;&amp;&quot;&#39;")
                .doesNotContain("Ada <admin>");
        verify(mailSender).send(message);
    }

    @Test
    @DisplayName("sendPasswordResetCode handles percent/hash application name")
    void sendPasswordResetCode_percentApplicationName_doesNotThrow() {
        MimeMessage message = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);

        assertThatCode(() -> emailService.sendPasswordResetCode("user@example.com", "123456"))
                .doesNotThrowAnyException();

        String html = ReflectionTestUtils.invokeMethod(emailService, "buildPasswordResetEmailHtml", "123456");
        assertThat(html)
                .contains("ProManage 100% #1")
                .contains("<div class=\"code\">123456</div>");
        verify(mailSender).send(message);
    }
}
