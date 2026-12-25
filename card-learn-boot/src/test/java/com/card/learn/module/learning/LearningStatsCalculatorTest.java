package com.card.learn.module.learning;

import com.card.learn.module.incentive.model.dto.StreakInfoDTO;
import com.card.learn.module.learning.model.vo.SubjectProgressVO;
import com.card.learn.module.learning.model.vo.SubjectStatusCountVO;
import com.card.learn.module.learning.model.vo.SubjectTotalVO;
import com.card.learn.module.learning.model.vo.UserStreakVO;
import com.card.learn.module.learning.support.LearningStatsCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * LearningStatsCalculator 纯逻辑单元测试（v4.4）
 */
class LearningStatsCalculatorTest {

    @Test
    void mapsQualityAndStatusBidirectionally() {
        assertEquals(0, LearningStatsCalculator.mapQualityToStatus(0));
        assertEquals(1, LearningStatsCalculator.mapQualityToStatus(1));
        assertEquals(1, LearningStatsCalculator.mapQualityToStatus(2));
        assertEquals(2, LearningStatsCalculator.mapQualityToStatus(3));
        assertEquals(2, LearningStatsCalculator.mapQualityToStatus(5));

        assertEquals(0, LearningStatsCalculator.mapStatusToQuality(0));
        assertEquals(2, LearningStatsCalculator.mapStatusToQuality(1));
        assertEquals(5, LearningStatsCalculator.mapStatusToQuality(2));
        assertEquals(2, LearningStatsCalculator.mapStatusToQuality(99));
    }

    @Test
    void buildsSubjectProgressWithRoundingAndSkipsZeroTotal() {
        SubjectTotalVO os = new SubjectTotalVO();
        os.setSubjectId(1L);
        os.setSubjectName("操作系统");
        os.setTotalCards(3);

        SubjectTotalVO empty = new SubjectTotalVO();
        empty.setSubjectId(2L);
        empty.setSubjectName("空科目");
        empty.setTotalCards(0);

        SubjectStatusCountVO mastered = new SubjectStatusCountVO();
        mastered.setSubjectId(1L);
        mastered.setStatus(2);
        mastered.setCount(2);

        SubjectStatusCountVO mixed = new SubjectStatusCountVO();
        mixed.setSubjectId(1L);
        mixed.setStatus(1);
        mixed.setCount(1);

        List<SubjectProgressVO> result = LearningStatsCalculator.buildSubjectProgressList(
                Arrays.asList(os, empty), Arrays.asList(mastered, mixed));

        assertEquals(1, result.size());
        assertEquals(2, result.get(0).getMasteredCount());
        assertEquals(3, result.get(0).getLearnedCount());
        assertEquals(66.7, result.get(0).getMasteryRate(), 0.001);
    }

    @Test
    void resetsCurrentStreakWhenLastStudyDateHasGap() {
        LocalDate today = LocalDate.of(2026, 12, 25);
        StreakInfoDTO streak = new StreakInfoDTO();
        streak.setCurrentStreak(12);
        streak.setLongestStreak(20);
        streak.setTotalDays(40);
        streak.setLastStudyDate(today.minusDays(2));

        UserStreakVO vo = new UserStreakVO();
        LearningStatsCalculator.applyStreakInfo(vo, streak, today);

        assertEquals(0, vo.getCurrentStreak());
        assertEquals(20, vo.getLongestStreak());
        assertEquals(40, vo.getTotalStudyDays());
    }

    @Test
    void handlesNullStreakSafely() {
        UserStreakVO vo = new UserStreakVO();
        LearningStatsCalculator.applyStreakInfo(vo, null, LocalDate.of(2026, 12, 25));

        assertEquals(0, vo.getCurrentStreak());
        assertEquals(0, vo.getLongestStreak());
        assertEquals(0, vo.getTotalStudyDays());
    }

    @Test
    void skipsNullStatusCountsGracefully() {
        SubjectTotalVO net = new SubjectTotalVO();
        net.setSubjectId(3L);
        net.setSubjectName("计算机网络");
        net.setTotalCards(10);

        SubjectStatusCountVO nullStatus = new SubjectStatusCountVO();
        nullStatus.setSubjectId(3L);
        nullStatus.setStatus(null);
        nullStatus.setCount(5);

        List<SubjectProgressVO> result = LearningStatsCalculator.buildSubjectProgressList(
                Collections.singletonList(net), Collections.singletonList(nullStatus));

        assertEquals(1, result.size());
        assertEquals(0, result.get(0).getLearnedCount());
        assertEquals(0.0, result.get(0).getMasteryRate(), 0.001);
    }
}
