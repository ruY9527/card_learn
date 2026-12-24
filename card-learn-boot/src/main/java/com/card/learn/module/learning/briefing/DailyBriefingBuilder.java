package com.card.learn.module.learning.briefing;

import com.card.learn.module.learning.model.vo.DailyBriefingVO;
import com.card.learn.module.learning.sprint.ExamRiskPredictor;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 每日备考晨报纯聚合组件（v3.3）
 * <p>
 * 将距考试天数、今日到期复习数、今日路线图待新学卡数、考前高危 Top-3、
 * 近 7 天错题数、连续打卡天数与行动建议文案聚合为单个 VO。
 * 无 Spring 依赖，便于单元测试；空数据与安全边界均输出兜底结果。
 */
public final class DailyBriefingBuilder {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int HIGH_RISK_TOP = 3;

    private DailyBriefingBuilder() {
    }

    public static DailyBriefingVO build(LocalDate today,
                                        boolean hasActiveRoadmap,
                                        String roadmapTitle,
                                        Long daysToExam,
                                        int todayDueReviewCount,
                                        int todayNewCardCount,
                                        int recentWrongCount,
                                        int currentStreak,
                                        List<ExamRiskPredictor.RiskCardItem> riskItems) {
        LocalDate anchor = today == null ? LocalDate.now() : today;
        DailyBriefingVO vo = new DailyBriefingVO();
        vo.setDate(anchor.format(DATE_FMT));
        vo.setHasActiveRoadmap(hasActiveRoadmap);
        vo.setRoadmapTitle(hasActiveRoadmap && roadmapTitle != null ? roadmapTitle : "");
        vo.setDaysToExam(hasActiveRoadmap && daysToExam != null ? Math.max(0L, daysToExam) : 0L);
        vo.setTodayDueReviewCount(Math.max(0, todayDueReviewCount));
        vo.setTodayNewCardCount(Math.max(0, todayNewCardCount));
        vo.setRecentWrongCount(Math.max(0, recentWrongCount));
        vo.setCurrentStreak(Math.max(0, currentStreak));

        List<ExamRiskPredictor.RiskCardItem> sorted = new ArrayList<ExamRiskPredictor.RiskCardItem>();
        if (riskItems != null) {
            for (ExamRiskPredictor.RiskCardItem item : riskItems) {
                if (item != null && "HIGH".equals(item.getRiskLevel())) {
                    sorted.add(item);
                }
            }
        }
        Collections.sort(sorted, new Comparator<ExamRiskPredictor.RiskCardItem>() {
            @Override
            public int compare(ExamRiskPredictor.RiskCardItem a, ExamRiskPredictor.RiskCardItem b) {
                int byScore = Integer.compare(b.getRiskScore(), a.getRiskScore());
                if (byScore != 0) {
                    return byScore;
                }
                return Long.compare(a.getCardId() == null ? 0L : a.getCardId(),
                        b.getCardId() == null ? 0L : b.getCardId());
            }
        });
        int topSize = Math.min(HIGH_RISK_TOP, sorted.size());
        for (int i = 0; i < topSize; i++) {
            ExamRiskPredictor.RiskCardItem item = sorted.get(i);
            DailyBriefingVO.HighRiskCardVO card = new DailyBriefingVO.HighRiskCardVO();
            card.setCardId(item.getCardId());
            card.setSubjectId(item.getSubjectId());
            card.setFrontContent(item.getFrontContent());
            card.setRiskScore(item.getRiskScore());
            card.setRiskLevel(item.getRiskLevel());
            card.setFailStreak(item.getFailStreak());
            vo.getHighRiskCards().add(card);
        }

        vo.setAdvice(buildAdvice(vo));
        return vo;
    }

    /**
     * 行动建议文案优先级：高危抢救 > 到期复习 > 路线图新学 > 错题清零 > 兜底鼓励。
     */
    private static String buildAdvice(DailyBriefingVO vo) {
        int highRisk = vo.getHighRiskCards().size();
        int due = vo.getTodayDueReviewCount();
        int newCards = vo.getTodayNewCardCount();
        int wrong = vo.getRecentWrongCount();

        if (highRisk > 0 && due > 0) {
            return "建议先抢救 " + highRisk + " 张高危卡，再完成 " + due + " 张到期复习";
        }
        if (highRisk > 0) {
            return "今日有 " + highRisk + " 张考前高危卡，建议优先抢救稳住失分点";
        }
        if (due > 0) {
            return "今日有 " + due + " 张到期复习，建议按遗忘曲线优先完成"
                    + (newCards > 0 ? "，再新学 " + newCards + " 张卡片" : "");
        }
        if (newCards > 0) {
            return "今日复习已清空，可推进 " + newCards + " 张路线图新学卡片";
        }
        if (wrong > 0) {
            return "今日暂无到期任务，建议到错题本集中攻克近 7 天的 " + wrong + " 张错题";
        }
        return "今日任务已全部清空，保持连续打卡节奏，稳步巩固即可";
    }
}
