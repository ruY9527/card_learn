package com.card.learn.module.content.model.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 流水线任务详情 VO（含阶段日志与质检报告）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PipelineJobDetailVO extends PipelineJobVO {

    private String qaReportMd;

    private List<PipelineStageLogVO> stageLogs;
}
