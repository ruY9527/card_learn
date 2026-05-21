package com.card.learn;

import javax.mail.*;
import javax.mail.internet.*;
import java.util.Properties;

/**
 * 独立 SMTP 连接测试，不依赖 Spring 上下文。
 * 用法：
 *   MAIL_USERNAME=xxx MAIL_PASSWORD=xxx mvn -pl . exec:java \
 *     -Dexec.mainClass=com.card.learn.SmtpConnectionTest -Dexec.classpathScope=test
 *
 * 或在 IDE 中直接运行，设置环境变量即可。
 */
public class SmtpConnectionTest {

    public static void main(String[] args) throws Exception {
        String host = System.getenv("MAIL_HOST");
        String port = System.getenv("MAIL_PORT");
        String username = System.getenv("MAIL_USERNAME");
        String password = System.getenv("MAIL_PASSWORD");

        if (host == null || host.isEmpty()) host = "smtp.exmail.qq.com";
        if (port == null || port.isEmpty()) port = "465";
        if (username == null || password == null) {
            System.err.println("请设置环境变量 MAIL_USERNAME 和 MAIL_PASSWORD");
            System.exit(1);
        }

        System.out.println("=== SMTP 连接测试 ===");
        System.out.println("Host: " + host);
        System.out.println("Port: " + port);
        System.out.println("Username: " + username);

        // 测试端口 465 + SSL
        System.out.println("\n--- 测试 465 + SSL ---");
        testConnection(host, 465, username, password, true, false);

        // 测试端口 587 + STARTTLS
        System.out.println("\n--- 测试 587 + STARTTLS ---");
        testConnection(host, 587, username, password, false, true);
    }

    private static void testConnection(String host, int port, String username, String password,
                                       boolean ssl, boolean starttls) {
        Properties props = new Properties();
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", String.valueOf(port));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.connectiontimeout", "10000");

        if (ssl) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.trust", host);
        }
        if (starttls) {
            props.put("mail.smtp.starttls.enable", "true");
        }

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });

        session.setDebug(true);

        try {
            Transport transport = session.getTransport("smtp");
            transport.connect(host, port, username, password);
            System.out.println("连接成功！");

            // 发送测试邮件
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(username));
            message.setRecipients(Message.RecipientType.TO,
                    InternetAddress.parse("1411091515@qq.com"));
            message.setSubject("【考研学习卡片】SMTP连接测试");
            message.setText("这是一封测试邮件，用于验证SMTP配置是否正确。\n\n"
                    + "配置信息：\n"
                    + "Host: " + host + "\n"
                    + "Port: " + port + "\n"
                    + "SSL: " + ssl + "\n"
                    + "STARTTLS: " + starttls);

            Transport.send(message);
            System.out.println("邮件发送成功！收件箱请查收。");

            transport.close();
        } catch (Exception e) {
            System.out.println("失败: " + e.getMessage());
            if (e.getCause() != null) {
                System.out.println("原因: " + e.getCause().getMessage());
            }
        }
    }
}
