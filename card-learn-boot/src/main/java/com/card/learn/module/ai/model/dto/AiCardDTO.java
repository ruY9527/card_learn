package com.card.learn.module.ai.model.dto;

import com.card.learn.module.content.model.dto.CardResourceDTO;
import lombok.Data;

import java.util.List;

/**
 * AI生成的卡片结果DTO
 */
@Data
public class AiCardDTO {

    /**
     * 卡片正面内容（问题）
     */
    private String frontContent;

    /**
     * 卡片反面内容（答案）
     */
    private String backContent;

    /**
     * 难度等级
     */
    private Integer difficultyLevel;

    /**
     * 标签列表
     */
    private List<String> tags;

    /**
     * 规则质检得分（0-100）
     */
    private Integer qualityScore;

    /**
     * 规则质检告警列表
     */
    private List<String> warnings;

    /**
     * 关联扩展资料列表（v6.7：URL 抽卡自动回填，批量保存时自动入库）
     */
    private List<CardResourceDTO> resources;

}