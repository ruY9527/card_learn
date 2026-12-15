package com.card.learn.infrastructure.mail;

/**
 * 邮件发送服务
 */
public interface IEmailService {

    /**
     * 发送注册验证码邮件
     */
    void sendVerifyCode(String to, String code);

    /**
     * 发送激活邮件
     */
    void sendActivateEmail(String to, String username, String activateUrl);

    /**
     * 发送重置密码验证码邮件
     */
    void sendResetCode(String to, String code);

    /**
     * 发送 HTML 内容邮件（复习提醒摘要等富文本场景）
     */
    void sendHtml(String to, String subject, String htmlContent);

}
