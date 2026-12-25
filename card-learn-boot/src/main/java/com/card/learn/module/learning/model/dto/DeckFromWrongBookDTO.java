package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 从错题本一键打包生成专项卡组 DTO（v3.9）
 */
@Data
public class DeckFromWrongBookDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 可选：仅打包指定科目的错题 */
    private Long subjectId;

    /** 可选：自定义卡组名称（默认「错题专项复习卡组」） */
    private String deckName;

    /** 可选：最多打包卡片数（默认 100，钳位 [1, 500]） */
    private Integer limit;
}
