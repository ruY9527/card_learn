package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 单章节原始统计（父节点聚合在 Java 侧完成）
 */
@Data
public class ChapterStatVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long chapterId;
    private int totalCards;
    private int masteredCards;
    private int dueCards;
}
