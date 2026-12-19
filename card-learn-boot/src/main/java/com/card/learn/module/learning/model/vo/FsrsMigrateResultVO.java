package com.card.learn.module.learning.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * SM-2 历史进度批量迁移至 FSRS 结果 VO（v1.9）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FsrsMigrateResultVO {

    private Integer migratedCount;

    private String schedulerAlgorithm;

    private Double desiredRetention;
}
