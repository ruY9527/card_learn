package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 向量索引增量重建结果 VO（v2.0）
 */
@Data
public class EmbeddingRebuildResultVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int totalScanned;
    private int updatedCount;
    private int skippedUnchanged;
    private String modelName;
}
