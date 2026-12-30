package com.card.learn.module.question.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 题目与知识卡片多对多语义关联表实体（v7.2）
 */
@Data
@TableName("biz_question_card_rel")
public class BizQuestionCardRel implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "rel_id", type = IdType.AUTO)
    private Long relId;

    private Long questionId;

    private Long cardId;

    /** PRIMARY/SECONDARY/PREREQUISITE/DISTRACTOR */
    private String relationRole;

    private String optionKey;

    private BigDecimal weight;

    private String relationNote;

    /** MANUAL/AI_MATCH/WRONG_TO_CARD/IMPORT */
    private String linkSource;

    /** APPROVED/PENDING/REJECTED */
    private String auditStatus;

    private Integer sortOrder;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
