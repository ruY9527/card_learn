package com.card.learn.infrastructure.mail;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.mail.IEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;

/**
 * 邮件发送服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements IEmailService {

    private final JavaMailSender mailSender;

    @Value("${email.from:noreply@example.com}")
    private String fromAddress;

    @Override
    public void sendVerifyCode(String to, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(to);
        message.setSubject(AppMessages.EMAIL_SUBJECT_REGISTER);
        message.setText(String.format(AppMessages.EMAIL_BODY_REGISTER_TEMPLATE, code));
        mailSender.send(message);
        log.info("注册验证码邮件已发送至: {}", to);
    }

    @Override
    public void sendActivateEmail(String to, String username, String activateUrl) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(to);
        message.setSubject(AppMessages.EMAIL_SUBJECT_ACTIVATE);
        message.setText(String.format(AppMessages.EMAIL_BODY_ACTIVATE_TEMPLATE, username, to, activateUrl));
        mailSender.send(message);
        log.info("激活邮件已发送至: {}", to);
    }

    @Override
    public void sendResetCode(String to, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(to);
        message.setSubject(AppMessages.EMAIL_SUBJECT_RESET);
        message.setText(String.format(AppMessages.EMAIL_BODY_RESET_TEMPLATE, code));
        mailSender.send(message);
        log.info("重置密码验证码邮件已发送至: {}", to);
    }

    @Override
    public void sendHtml(String to, String subject, String htmlContent) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            mailSender.send(message);
            log.info("HTML 邮件已发送至: {}", to);
        } catch (MessagingException e) {
            log.error("HTML 邮件构建失败: {}", e.getMessage());
            throw new BusinessException(AppMessages.EMAIL_SEND_FAILED);
        }
    }

}
