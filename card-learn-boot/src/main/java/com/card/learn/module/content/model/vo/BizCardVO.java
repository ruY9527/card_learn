package com.card.learn.module.content.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识点卡片VO（字段与 BizCard 实体完全一致，仅用于对外返回）
 */
@Data
public class BizCardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    private Long subjectId;

    private Long chapterId;

    private String cardType;

    /** 挖空数量（挖空卡有效） */
    private Integer clozeCount;

    private String frontContent;

    private String backContent;

    private Integer difficultyLevel;

    private String auditStatus;

    private Long createBy;

    private Long auditUserId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    private String auditRemark;

    private String delFlag;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long updateBy;
}
