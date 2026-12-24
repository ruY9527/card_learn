package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 全局统一搜索聚合结果（v3.5）
 * <p>
 * 分类返回已审核卡片、章节目录与已发布真题题干；
 * 真题结果严格仅含题干与试卷名，不含 answer / analysis 字段。
 */
@Data
public class UnifiedSearchVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String keyword;
    private List<CardHit> cards = new ArrayList<CardHit>();
    private List<ChapterHit> chapters = new ArrayList<ChapterHit>();
    private List<QuestionHit> questions = new ArrayList<QuestionHit>();

    @Data
    public static class CardHit implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long cardId;
        private Long subjectId;
        private Long chapterId;
        private String cardType;
        private String frontContent;
    }

    @Data
    public static class ChapterHit implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long chapterId;
        private Long subjectId;
        private String chapterName;
        private String description;
    }

    @Data
    public static class QuestionHit implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long questionId;
        private Long paperId;
        private String paperTitle;
        private Long subjectId;
        private String questionType;
        private String stem;
    }
}
