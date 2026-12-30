package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 题卡关联批量审核 DTO（v7.2）
 */
@Data
public class QuestionRelAuditBatchDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<Long> relIds;

    /** APPROVED / REJECTED */
    private String auditStatus;
}
