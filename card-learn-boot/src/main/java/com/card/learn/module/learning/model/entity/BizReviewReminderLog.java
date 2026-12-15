package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 复习提醒发送幂等日志表（v1.5）
 */
@Data
@TableName("biz_review_reminder_log")
public class BizReviewReminderLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 提醒日期 */
    private LocalDate remindDate;

    /** 渠道: IN_APP / EMAIL / PUSH / WECHAT_SUB */
    private String channel;

    /** 触发时的待复习卡数 */
    private Integer dueCount;

    /** 状态(1成功 0失败) */
    private Integer status;

    /** 失败原因 */
    private String errorMsg;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
