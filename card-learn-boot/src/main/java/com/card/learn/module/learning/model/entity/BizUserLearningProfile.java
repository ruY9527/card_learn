package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户学习习惯画像与提醒偏好表（v1.5）
 */
@Data
@TableName("biz_user_learning_profile")
public class BizUserLearningProfile implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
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

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
