package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 独立单题作答判分与假会检测结果 VO（v7.2）
 */
@Data
public class QuestionAttemptResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long attemptId;

    private Long questionId;

    /** 1正确 0错误 */
    private Integer isCorrect;

    /** 是否自动判分（客观题 true；主观题需自评 false） */
    private Boolean autoGraded;

    private String userAnswer;

    private String correctAnswer;

    private String analysis;

    private String mistakeReasonTag;

    /** 假会预警：用户做错本题，且本题关联卡片中有已被标记为「已掌握」的卡片 */
    private Boolean fakeMasteryWarning;

    private List<Long> fakeMasteryCardIds;

    private List<String> fakeMasteryCardTitles;

    /** 本题关联的所有知识卡片（含掌握态，便于一键溯源复习） */
    private List<QuestionCardLinkVO> linkedCards;

    private QuestionUserStatVO userStat;
}
