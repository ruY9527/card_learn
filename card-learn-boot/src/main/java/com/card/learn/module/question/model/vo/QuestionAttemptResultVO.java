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

    /** 选项级精准命中干扰卡（答错时按用户所选 optionKey / DISTRACTOR 角色匹配，v7.4） */
    private List<QuestionCardLinkVO> matchedDistractorCards;

    /** 前置知识补基卡（PREREQUISITE 角色，v7.4） */
    private List<QuestionCardLinkVO> prerequisiteCards;

    /** 自动降级进入今日复习队列的假会卡片 ID（v7.4） */
    private List<Long> autoDemotedCardIds;

    /** 答对后正向巩固的关联主考点卡片标题（v7.4） */
    private List<String> reinforcedCardTitles;

    /** 本次刷题获得的经验值（v7.4） */
    private Integer expAwarded;

    private QuestionUserStatVO userStat;
}
