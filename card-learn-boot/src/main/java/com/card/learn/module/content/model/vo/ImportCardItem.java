package com.card.learn.module.content.model.vo;

import com.card.learn.module.content.model.dto.CardResourceDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 通用待导入/候选卡片项（Phase 2 流水线审阅 & Phase 3 多格式导入共用）
 */
@Data
public class ImportCardItem implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 序号（0-based） */
    private Integer index;

    private String frontContent;

    private String backContent;

    private Integer difficultyLevel;

    /** 卡片类型：QA / CLOZE */
    private String cardType;

    /** 标签列表 */
    private List<String> tags;

    /** 章节路径面包屑，如 "第一章 概述 > 1.2 性能指标" */
    private String chapterPath;

    /** 质检分（流水线场景） */
    private Integer qaScore;

    /** 质检原因/告警列表 */
    private List<String> qaReasons;

    /** 预演检测：是否与存量卡片重复 */
    private Boolean duplicate;

    /** 若重复，对应的存量卡片ID */
    private Long existingCardId;

    /** 扩展资料外链列表（v6.7 导入导出携带） */
    private List<CardResourceDTO> resources;
}
