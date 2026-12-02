package com.card.learn.module.community.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户反馈VO（字段与 BizFeedback 实体完全一致，仅用于对外返回）
 */
@Data
public class BizFeedbackVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    private Long cardId;

    private Long majorId;

    private Long subjectId;

    private String type;

    private Integer rating;

    private String content;

    private String contact;

    private String images;

    private String status;

    private String adminReply;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long createBy;

    private Long updateBy;
}
