package com.card.learn.module.report;

import com.card.learn.module.learning.model.vo.SubjectLearnStatsVO;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.module.report.mapper.BizDailyStatsSnapshotMapper;
import com.card.learn.module.report.model.vo.ReportDetailVO;
import com.card.learn.module.report.model.vo.SubjectAnalysisVO;
import com.card.learn.module.report.model.vo.SuggestionVO;
import com.card.learn.module.report.service.impl.ReportMetricsCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * v6.9 ReportMetricsCalculator 单测：口径分离（已学掌握率 vs 覆盖率）与跨专业 0% 建议去噪
 */
@ExtendWith(MockitoExtension.class)
class ReportMetricsCalculatorTest {

    @Mock private IBizUserProgressService progressService;
    @Mock private IBizStudyHistoryService studyHistoryService;
    @Mock private IWeakPointService weakPointService;
    @Mock private BizDailyStatsSnapshotMapper dailyStatsMapper;

    private ReportMetricsCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new ReportMetricsCalculator(progressService, studyHistoryService, weakPointService, dailyStatsMapper);
    }

    @Test
    void subjectAnalysisSeparatesLearnedMasteryAndCoverageAndSortsStartedFirst() {
        SubjectLearnStatsVO nursing = new SubjectLearnStatsVO();
        nursing.setSubjectId(1L);
        nursing.setSubjectName("内科护理学");
        nursing.setMajorName("308 护理综合");
        nursing.setTotalCards(90L);
        nursing.setMasteredCount(0L);
        nursing.setFuzzyCount(0L);

        SubjectLearnStatsVO ds = new SubjectLearnStatsVO();
        ds.setSubjectId(2L);
        ds.setSubjectName("数据结构");
        ds.setMajorName("408 计算机");
        ds.setTotalCards(100L);
        ds.setMasteredCount(3L);
        ds.setFuzzyCount(3L);

        when(progressService.getSubjectStats(7L)).thenReturn(Arrays.asList(nursing, ds));

        List<SubjectAnalysisVO> list = calculator.buildSubjectAnalysis(7L, LocalDate.now().minusDays(6), LocalDate.now());
        assertEquals(2, list.size());
        // Started subject sorted first
        assertEquals("数据结构", list.get(0).getSubjectName());
        assertEquals(Integer.valueOf(6), list.get(0).getStudied());
        assertEquals(Integer.valueOf(50), list.get(0).getLearnedMasteryRate());
        assertEquals(Integer.valueOf(3), list.get(0).getMasteryRate());
    }

    @Test
    void suggestionsSkipUnstartedCrossMajorSubjects() {
        SubjectAnalysisVO unstarted = new SubjectAnalysisVO();
        unstarted.setSubjectName("内科护理学");
        unstarted.setTotalCards(90);
        unstarted.setStudied(0);
        unstarted.setMastered(0);
        unstarted.setMasteryRate(0);
        unstarted.setLearnedMasteryRate(0);

        SubjectAnalysisVO startedLow = new SubjectAnalysisVO();
        startedLow.setSubjectName("计算机组成原理");
        startedLow.setTotalCards(63);
        startedLow.setStudied(10);
        startedLow.setMastered(2);
        startedLow.setMasteryRate(3);
        startedLow.setLearnedMasteryRate(20);

        ReportDetailVO detail = new ReportDetailVO();
        detail.setSubjectAnalysis(Arrays.asList(unstarted, startedLow));

        List<SuggestionVO> suggestions = calculator.buildSuggestions(detail);
        assertEquals(1, suggestions.size());
        assertTrue(suggestions.get(0).getContent().contains("计算机组成原理"));
        assertFalse(suggestions.get(0).getContent().contains("内科护理学"));
    }
}
