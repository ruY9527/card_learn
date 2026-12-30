package com.card.learn.module.question.model.entity;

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
 * 用户题目聚合统计与错题/收藏状态实体（v7.2）
 */
@Data
@TableName("biz_user_question_stat")
public class BizUserQuestionStat implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "stat_id", type = IdType.AUTO)
    private Long statId;

    private Long userId;

    private Long questionId;

    private Integer attemptCount;

    private Integer correctCount;

    private Integer wrongCount;

    private Integer lastIsCorrect;

    private String lastUserAnswer;

    private String lastMistakeReason;

    private Integer favorited;

    private String personalNote;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextRetryAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastAttemptAt;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
