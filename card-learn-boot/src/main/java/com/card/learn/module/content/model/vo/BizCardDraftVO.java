package com.card.learn.module.content.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 待审卡片草稿VO（字段与 BizCardDraft 实体完全一致，仅用于对外返回）
 */
@Data
public class BizCardDraftVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long draftId;

    private Long subjectId;

    private String frontContent;

    private String backContent;

    private Integer difficultyLevel;

    private Long createBy;

    private String tagIds;

    private String auditStatus;

    private Long auditUserId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    private String auditRemark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long updateBy;
}
