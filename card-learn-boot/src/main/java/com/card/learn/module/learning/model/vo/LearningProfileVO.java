package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户学习习惯画像与提醒偏好 VO
 */
@Data
public class LearningProfileVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    /** 高频活跃开始小时(0-23) */
    private Integer activeHourStart;

    /** 高频活跃结束小时(0-23) */
    private Integer activeHourEnd;

    /** 每日复习上限(10-200) */
    private Integer dailyReviewCap;

    /** 是否开启复习提醒(0关 1开) */
    private Integer reminderEnabled;

    /** 偏好提醒小时(0-23) */
    private Integer reminderHour;

    /** 免打扰开始小时 */
    private Integer quietHourStart;

    /** 免打扰结束小时 */
    private Integer quietHourEnd;

    /** 是否开启邮件提醒(0关 1开) */
    private Integer emailReminderEnabled;

    /** 是否开启站内/推送提醒(0关 1开) */
    private Integer pushReminderEnabled;

    /** 上次画像计算时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastProfiledTime;
}
