package com.card.learn.module.learning.roadmap;

import com.card.learn.common.constant.MilestoneStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.converter.LearningViewConverter;
import com.card.learn.module.learning.model.entity.BizRoadmapMilestone;
import com.card.learn.module.learning.model.entity.BizStudyRoadmap;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 备考路线图日期解析、JSON 编解码与详情 VO 组装纯辅助类（v4.3 从 StudyRoadmapServiceImpl 解压）
 */
public final class RoadmapAssembleSupport {

    private RoadmapAssembleSupport() {
    }

    public static LocalDate parseExamDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new BusinessException("请设置目标考试日期");
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            throw new BusinessException("考试日期格式应为 yyyy-MM-dd");
        }
    }

    public static String writeSubjectIds(ObjectMapper objectMapper, List<Long> ids) {
        try {
            return objectMapper.writeValueAsString(ids);
        } catch (Exception e) {
            return "[]";
        }
    }

    public static List<Long> readSubjectIds(ObjectMapper objectMapper, String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    public static RoadmapDetailVO buildDetailVO(BizStudyRoadmap roadmap,
                                                List<Long> subjectIds,
                                                List<BizRoadmapMilestone> rows,
                                                Map<Long, String> subjectNames,
                                                Map<String, Integer> chapterLearnedMap,
                                                Boolean overloadedOverride,
                                                Integer suggestedOverride) {
        LocalDate today = LocalDate.now();
        int totalTarget = 0;
        int totalCompleted = 0;
        int behindCards = 0;
        boolean anyBehind = false;

        RoadmapDetailVO vo = LearningViewConverter.INSTANCE.toRoadmapDetailBase(roadmap);
        vo.setDaysToExam(Math.max(0L, ChronoUnit.DAYS.between(today, roadmap.getTargetExamDate())));
        vo.setSubjectIds(subjectIds);

        for (BizRoadmapMilestone m : rows) {
            String bucketKey = m.getSubjectId() + "::" + (m.getChapterId() == null ? "NONE" : m.getChapterId());
            int learnedInBucket = chapterLearnedMap.containsKey(bucketKey) ? chapterLearnedMap.get(bucketKey) : 0;
            int target = m.getTargetCards() == null ? 0 : m.getTargetCards();
            int completed = Math.min(target, Math.max(m.getCompletedCards() == null ? 0 : m.getCompletedCards(), learnedInBucket));
            MilestoneStatus ms = AdaptiveRoadmapPlanner.evaluateStatus(today, m.getStartDate(), m.getEndDate(), target, completed);
            if (ms == MilestoneStatus.BEHIND) {
                anyBehind = true;
                behindCards += Math.max(0, target - completed);
            }
            totalTarget += target;
            totalCompleted += completed;

            vo.getMilestones().add(LearningViewConverter.INSTANCE.toMilestoneVO(
                    m, subjectNames.get(m.getSubjectId()), target, completed, ms.getCode()));
        }

        vo.setTotalTargetCards(totalTarget);
        vo.setTotalCompletedCards(totalCompleted);
        vo.setCompletionRatePercent(totalTarget == 0 ? 100.0 : Math.round((totalCompleted * 1000.0) / totalTarget) / 10.0);
        vo.setBehindCards(behindCards);
        vo.setPaceStatus(totalTarget > 0 && totalCompleted >= totalTarget
                ? MilestoneStatus.COMPLETED.getCode()
                : (anyBehind ? MilestoneStatus.BEHIND.getCode() : MilestoneStatus.ON_TRACK.getCode()));

        int effectiveDays = (int) Math.max(7L, vo.getDaysToExam() - roadmap.getSprintReserveDays());
        int remainingTotal = Math.max(0, totalTarget - totalCompleted);
        vo.setOverloaded(overloadedOverride != null ? overloadedOverride : remainingTotal > roadmap.getDailyNewCards() * effectiveDays);
        vo.setSuggestedDailyNewCards(suggestedOverride != null ? suggestedOverride
                : Math.max(5, Math.min(100, (remainingTotal + effectiveDays - 1) / effectiveDays)));
        return vo;
    }
}
