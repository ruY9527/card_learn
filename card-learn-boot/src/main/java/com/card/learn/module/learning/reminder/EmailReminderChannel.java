package com.card.learn.module.learning.reminder;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.infrastructure.mail.IEmailService;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.SmartReviewCardVO;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 邮件提醒通道：复用 IEmailService 发送 HTML 复习摘要邮件。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailReminderChannel implements ReminderChannel {

    public static final String CHANNEL = "EMAIL";

    private static final int SWITCH_ON = 1;
    private static final int TOP_CARD_LIMIT = 3;
    private static final int TITLE_MAX_LENGTH = 80;

    private final ISysUserService sysUserService;

    private final IEmailService emailService;

    @Value("${email.review-base-url:http://localhost:5173/learn/study}")
    private String reviewBaseUrl;

    @Override
    public String getChannel() {
        return CHANNEL;
    }

    @Override
    public boolean isEnabled(BizUserLearningProfile profile) {
        return profile != null && profile.getEmailReminderEnabled() != null
                && profile.getEmailReminderEnabled().intValue() == SWITCH_ON;
    }

    @Override
    public boolean send(ReminderContext context) {
        if (context == null || context.getUserId() == null) {
            return false;
        }
        SysUser user = sysUserService.getById(context.getUserId());
        if (user == null || user.getEmail() == null || user.getEmail().trim().isEmpty()) {
            context.markFailure("用户未绑定邮箱");
            log.debug("邮件提醒跳过：用户未绑定邮箱 userId={}", context.getUserId());
            return false;
        }
        int dueCount = context.getDueCount() == null ? 0 : context.getDueCount().intValue();
        String subject = AppMessages.EMAIL_SUBJECT_REVIEW_REMINDER + "（" + dueCount + " 张待复习）";
        emailService.sendHtml(user.getEmail().trim(), subject, buildHtml(context));
        return true;
    }

    private String buildHtml(ReminderContext context) {
        int dueCount = context.getDueCount() == null ? 0 : context.getDueCount().intValue();
        StringBuilder sb = new StringBuilder();
        sb.append("<div style=\"font-family:Arial,'Microsoft YaHei',sans-serif;color:#1a1d26;line-height:1.7;\">");
        sb.append("<h2 style=\"color:#4F63F0;\">今日复习提醒</h2>");
        sb.append("<p>今天共有 <strong>").append(dueCount)
                .append("</strong> 张卡片待复习，记得按时巩固记忆哦。</p>");

        List<SmartReviewCardVO> topCards = context.getTopCards();
        if (topCards != null && !topCards.isEmpty()) {
            sb.append("<div style=\"margin:16px 0;padding:16px;border-radius:12px;background:#f4f6fa;\">");
            sb.append("<p style=\"margin:0 0 8px;font-weight:600;\">TOP ").append(TOP_CARD_LIMIT)
                    .append(" 高危卡片</p>");
            sb.append("<ol style=\"margin:0;padding-left:20px;\">");
            int count = 0;
            for (SmartReviewCardVO card : topCards) {
                if (card == null || card.getFrontContent() == null) {
                    continue;
                }
                if (count >= TOP_CARD_LIMIT) {
                    break;
                }
                sb.append("<li>").append(escapeHtml(abbreviate(card.getFrontContent()))).append("</li>");
                count++;
            }
            sb.append("</ol></div>");
        }

        sb.append("<p><a href=\"").append(escapeHtml(reviewBaseUrl))
                .append("\" style=\"display:inline-block;padding:10px 20px;border-radius:8px;")
                .append("background:#4F63F0;color:#ffffff;text-decoration:none;\">开始智能复习</a></p>");
        sb.append("<p style=\"color:#8c93a3;font-size:12px;\">")
                .append("如果不想收到此类邮件，可在学习端「复习设置」中关闭邮件提醒。</p>");
        sb.append("</div>");
        return sb.toString();
    }

    private String abbreviate(String text) {
        String normalized = text.replace('\n', ' ').replace('\r', ' ').trim();
        if (normalized.length() <= TITLE_MAX_LENGTH) {
            return normalized;
        }
        return normalized.substring(0, TITLE_MAX_LENGTH) + "...";
    }

    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
