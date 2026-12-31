package com.card.learn.module.content.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 知识卡片管理端批量治理请求 DTO（v7.3）
 */
@Data
public class CardBatchUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 选中的卡片 ID 列表 */
    private List<Long> cardIds;

    /** SET_CHAPTER / SET_DIFFICULTY / ADD_TAGS / REPLACE_TAGS / DELETE */
    private String action;

    /** 目标章节 ID（action=SET_CHAPTER 时生效，null 表示移出章节） */
    private Long chapterId;

    /** 目标难度 1-5（action=SET_DIFFICULTY 时生效） */
    private Integer difficultyLevel;

    /** 标签 ID 集合（action=ADD_TAGS / REPLACE_TAGS 时生效） */
    private List<Long> tagIds;
}
