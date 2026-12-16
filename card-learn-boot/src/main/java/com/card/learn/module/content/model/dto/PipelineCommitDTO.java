package com.card.learn.module.content.model.dto;

import lombok.Data;

import java.util.List;

/**
 * 流水线候选卡分档提交入库 DTO（v1.7）
 */
@Data
public class PipelineCommitDTO {

    /** 分档：passed / review / rejected */
    private String grade = "passed";

    /** 选中的候选卡下标列表（为空表示整档提交） */
    private List<Integer> selectedIndexes;

    /** 入库目标：PUBLISHED（直接发布） / AUDIT（进入审批草稿表） */
    private String target = "PUBLISHED";

    /** 重复处理策略：SKIP / UPDATE */
    private String duplicateStrategy = "SKIP";

    /** 是否按 chapterPath 自动创建/绑定章节 */
    private Boolean autoCreateChapter = Boolean.TRUE;
}
