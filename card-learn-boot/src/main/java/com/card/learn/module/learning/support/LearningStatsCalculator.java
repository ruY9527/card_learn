package com.card.learn.module.learning.support;

import com.card.learn.common.constant.StudyStatus;
import com.card.learn.module.incentive.model.dto.StreakInfoDTO;
import com.card.learn.module.learning.model.vo.SubjectProgressVO;
import com.card.learn.module.learning.model.vo.SubjectStatusCountVO;
import com.card.learn.module.learning.model.vo.SubjectTotalVO;
import com.card.learn.module.learning.model.vo.UserStreakVO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习评分映射、科目掌握度与连续打卡计算纯辅助类（v4.3 从 LearningServiceImpl 解压）
 */
public final class LearningStatsCalculator {

    private static final int QUALITY_FORGOTTEN = 0;
    private static final int QUALITY_VAGUE = 2;
    private static final int QUALITY_MASTERED = 5;
    private static final int STATUS_UNLEARNED = 0;
    private static final int STATUS_MIXED = 1;
    private static final int STATUS_MASTERED = StudyStatus.MASTERED.getCode();
    private static final int QUALITY_MASTER_THRESHOLD = 3;
    private static final int QUALITY_MIXED_THRESHOLD = 1;
    private static final double PERCENT_SCALE = 1000.0;
    private static final double PERCENT_ROUND = 10.0;

    private LearningStatsCalculator() {
    }

    public static int mapQualityToStatus(int quality) {
        if (quality >= QUALITY_MASTER_THRESHOLD) {
            return STATUS_MASTERED;
        }
        if (quality >= QUALITY_MIXED_THRESHOLD) {
            return STATUS_MIXED;
        }
        return STATUS_UNLEARNED;
    }

    public static int mapStatusToQuality(int status) {
        if (status == STATUS_UNLEARNED) {
            return QUALITY_FORGOTTEN;
        }
        if (status == STATUS_MASTERED) {
            return QUALITY_MASTERED;
        }
        return QUALITY_VAGUE;
    }

    public static List<SubjectProgressVO> buildSubjectProgressList(List<SubjectTotalVO> totals,
                                                                   List<SubjectStatusCountVO> statusCounts) {
        Map<Long, Map<Integer, Integer>> statusMap = new HashMap<Long, Map<Integer, Integer>>();
        for (SubjectStatusCountVO statusCount : statusCounts) {
            if (statusCount.getStatus() == null) {
                continue;
            }
            Map<Integer, Integer> inner = statusMap.get(statusCount.getSubjectId());
            if (inner == null) {
                inner = new HashMap<Integer, Integer>();
                statusMap.put(statusCount.getSubjectId(), inner);
            }
            inner.put(statusCount.getStatus(), statusCount.getCount());
        }

        List<SubjectProgressVO> result = new ArrayList<SubjectProgressVO>();
        for (SubjectTotalVO total : totals) {
            if (total.getTotalCards() == null || total.getTotalCards() == 0) {
                continue;
            }
            SubjectProgressVO vo = new SubjectProgressVO();
            vo.setSubjectId(total.getSubjectId());
            vo.setSubjectName(total.getSubjectName());
            vo.setMajorId(total.getMajorId());
            vo.setMajorName(total.getMajorName());
            vo.setTotalCards(total.getTotalCards());

            Map<Integer, Integer> statusCount = statusMap.get(total.getSubjectId());
            int masteredCount = 0;
            int mixedCount = 0;
            if (statusCount != null) {
                Integer mastered = statusCount.get(STATUS_MASTERED);
                masteredCount = mastered != null ? mastered : 0;
                Integer mixed = statusCount.get(STATUS_MIXED);
                mixedCount = mixed != null ? mixed : 0;
            }
            vo.setMasteredCount(masteredCount);
            vo.setLearnedCount(mixedCount + masteredCount);
            vo.setMasteryRate(Math.round(masteredCount * PERCENT_SCALE / total.getTotalCards()) / PERCENT_ROUND);
            result.add(vo);
        }
        return result;
    }

    public static void applyStreakInfo(UserStreakVO vo, StreakInfoDTO streak, LocalDate today) {
        if (streak == null) {
            vo.setCurrentStreak(0);
            vo.setLongestStreak(0);
            vo.setTotalStudyDays(0);
            return;
        }
        int currentStreak = streak.getCurrentStreak() != null ? streak.getCurrentStreak() : 0;
        LocalDate lastStudyDate = streak.getLastStudyDate();
        if (lastStudyDate != null && lastStudyDate.isBefore(today.minusDays(1))) {
            currentStreak = 0;
        }
        vo.setCurrentStreak(currentStreak);
        vo.setLongestStreak(streak.getLongestStreak() != null ? streak.getLongestStreak() : 0);
        vo.setTotalStudyDays(streak.getTotalDays() != null ? streak.getTotalDays() : 0);
    }
}
