package com.adjectus.auditops.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

  @Mock private JavaMailSender mailSender;

  private EmailService emailService;

  @BeforeEach
  void setUp() {
    emailService = new EmailService(mailSender);
    ReflectionTestUtils.setField(emailService, "fromAddress", "noreply@example.com");
  }

  @Test
  void testSendSimpleMessage() {
    emailService.sendSimpleMessage("test@example.com", "Test Subject", "Hello World");

    ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(mailSender, times(1)).send(captor.capture());

    SimpleMailMessage sent = captor.getValue();
    assertThat(sent.getFrom()).isEqualTo("noreply@example.com");
    assertThat(sent.getTo()).containsExactly("test@example.com");
    assertThat(sent.getSubject()).isEqualTo("Test Subject");
    assertThat(sent.getText()).isEqualTo("Hello World");
  }

  @Test
  void testSendHtmlMessage() throws Exception {
    MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
    when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

    emailService.sendHtmlMessage("test@example.com", "HTML Subject", "<h1>Hello</h1>");

    verify(mailSender, times(1)).createMimeMessage();
    verify(mailSender, times(1)).send(any(MimeMessage.class));
  }
}
