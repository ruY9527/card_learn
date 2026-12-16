package com.card.learn.module.content.model.dto;

import lombok.Data;

/**
 * 流水线任务分页查询 DTO（v1.7）
 */
@Data
public class PipelineJobQueryDTO {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    private Long subjectId;

    private String status;
}
