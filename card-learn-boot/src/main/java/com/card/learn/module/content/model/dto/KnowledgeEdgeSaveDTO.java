package com.card.learn.module.content.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 新增知识图谱关联边 DTO（v2.0）
 */
@Data
public class KnowledgeEdgeSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private Long sourceCardId;
    private Long targetCardId;
    private String edgeType;
    private BigDecimal weight;
    private String reason;
}
