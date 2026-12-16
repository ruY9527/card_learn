package com.card.learn.module.content.model.dto;

import lombok.Data;

/**
 * 流水线断点续跑 DTO（v1.7）
 */
@Data
public class PipelineRetryDTO {

    /** 从指定阶段开始重跑（PARSE/CHUNK/EXTRACT/VALIDATE），为空则从失败阶段继续 */
    private String fromStage;

    /** 是否强制忽略已有断点产物 */
    private Boolean force;
}
