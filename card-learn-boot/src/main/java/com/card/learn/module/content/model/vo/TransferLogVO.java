package com.card.learn.module.content.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 批量导入导出审计记录 VO（v1.7）
 */
@Data
public class TransferLogVO {

    private Long id;

    private Long userId;

    private String direction;

    private String format;

    private String scopeType;

    private Long scopeId;

    private String fileName;

    private Integer totalCount;

    private Integer insertedCount;

    private Integer updatedCount;

    private Integer skippedCount;

    private Integer failedCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
