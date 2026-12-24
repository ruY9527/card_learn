package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 个人近 7 天错题复盘周报（v3.2）
 */
@Data
public class WrongWeeklyDigestVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String rangeStart;
    private String rangeEnd;
    private int totalWrongCount;
    private int recentWrongCount;
    private int repeatFailCount;
    private int suggestedDailyCards;
    private String advice;
    private List<SubjectShareVO> subjectShares = new ArrayList<SubjectShareVO>();
    private List<TopRepeatCardVO> topRepeatCards = new ArrayList<TopRepeatCardVO>();

    @Data
    public static class SubjectShareVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long subjectId;
        private String subjectName;
        private int count;
        private double percent;
    }

    @Data
    public static class TopRepeatCardVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long cardId;
        private Long subjectId;
        private String subjectName;
        private String frontContent;
        private int failStreak;
        private String lastStudyTime;
    }
}
