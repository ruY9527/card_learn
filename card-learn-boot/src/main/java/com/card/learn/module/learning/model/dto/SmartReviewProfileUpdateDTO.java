package com.card.learn.module.learning.model.dto;

import com.card.learn.common.constant.AppMessages;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

/**
 * 更新用户学习习惯画像与提醒偏好 DTO
 */
@Data
public class SmartReviewProfileUpdateDTO {

    /** 每日复习上限(10-200) */
    @Min(value = 10, message = AppMessages.SMART_REVIEW_CAP_INVALID)
    @Max(value = 200, message = AppMessages.SMART_REVIEW_CAP_INVALID)
    private Integer dailyReviewCap;

    /** 是否开启复习提醒(0关 1开) */
    @Min(value = 0, message = AppMessages.SMART_REVIEW_SWITCH_INVALID)
    @Max(value = 1, message = AppMessages.SMART_REVIEW_SWITCH_INVALID)
    private Integer reminderEnabled;

    /** 偏好提醒小时(0-23) */
    @Min(value = 0, message = AppMessages.SMART_REVIEW_HOUR_INVALID)
    @Max(value = 23, message = AppMessages.SMART_REVIEW_HOUR_INVALID)
    private Integer reminderHour;

    /** 免打扰开始小时(0-23) */
    @Min(value = 0, message = AppMessages.SMART_REVIEW_HOUR_INVALID)
    @Max(value = 23, message = AppMessages.SMART_REVIEW_HOUR_INVALID)
    private Integer quietHourStart;

    /** 免打扰结束小时(0-23) */
    @Min(value = 0, message = AppMessages.SMART_REVIEW_HOUR_INVALID)
    @Max(value = 23, message = AppMessages.SMART_REVIEW_HOUR_INVALID)
    private Integer quietHourEnd;

    /** 是否开启邮件提醒(0关 1开) */
    @Min(value = 0, message = AppMessages.SMART_REVIEW_SWITCH_INVALID)
    @Max(value = 1, message = AppMessages.SMART_REVIEW_SWITCH_INVALID)
    private Integer emailReminderEnabled;

    /** 是否开启站内/推送提醒(0关 1开) */
    @Min(value = 0, message = AppMessages.SMART_REVIEW_SWITCH_INVALID)
    @Max(value = 1, message = AppMessages.SMART_REVIEW_SWITCH_INVALID)
    private Integer pushReminderEnabled;
}
