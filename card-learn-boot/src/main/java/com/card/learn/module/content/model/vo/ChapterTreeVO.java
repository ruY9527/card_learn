package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 章节树节点（含登录态掌握率聚合）
 */
@Data
public class ChapterTreeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long chapterId;
    private Long subjectId;
    private Long parentId;
    private String chapterName;
    private Integer orderNum;
    private String description;

    /** 本章及子章节卡片总数 */
    private int totalCards;

    /** 已掌握卡片数 */
    private int masteredCards;

    /** 待复习/未掌握卡片数 */
    private int dueCards;

    /** 掌握率（0-100，保留1位小数） */
    private double masteryRate;

    private List<ChapterTreeVO> children = new ArrayList<ChapterTreeVO>();
}
