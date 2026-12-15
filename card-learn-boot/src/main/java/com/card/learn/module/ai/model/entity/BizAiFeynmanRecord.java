package com.card.learn.module.ai.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 费曼自测 AI 批改记录表
 */
@Data
@TableName("biz_ai_feynman_record")
public class BizAiFeynmanRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 卡片ID */
    private Long cardId;

    /** 用户复述内容 */
    private String userAnswer;

    /** AI 综合评分(0-100) */
    private Integer score;

    /** 准确性得分(0-100) */
    private Integer accuracyScore;

    /** 完整性得分(0-100) */
    private Integer completenessScore;

    /** AI 批改反馈与遗漏点 */
    private String feedbackMarkdown;

    /** 建议掌握状态(0不熟 1模糊 2掌握) */
    private Integer suggestedStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
