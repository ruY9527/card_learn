package com.card.learn.module.learning;

import com.card.learn.module.learning.algorithm.FsrsCalibrator;
import com.card.learn.module.learning.exam.ExamPaperScorer;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamReportVO;
import com.card.learn.module.learning.model.vo.FsrsCalibrateResultVO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class V2ExamAndCalibrationTest {

    @Test
    void fsrsCalibratorRejectsTooFewSamples() {
        List<FsrsCalibrator.ReviewSample> samples = new ArrayList<FsrsCalibrator.ReviewSample>();
        for (int i = 0; i < 20; i++) {
            samples.add(new FsrsCalibrator.ReviewSample(2.0, 2.0, true));
        }
        FsrsCalibrateResultVO result = FsrsCalibrator.calibrate(samples);
        assertFalse(result.isCalibrated());
        assertEquals(20, result.getSampleCount());
        assertEquals(1.0, result.getStabilityScaleFactor(), 1e-6);
    }

    @Test
    void fsrsCalibratorFindsScaleNotWorseThanBaseline() {
        List<FsrsCalibrator.ReviewSample> samples = new ArrayList<FsrsCalibrator.ReviewSample>();
        for (int i = 0; i < 120; i++) {
            boolean recalled = (i % 10 != 0);
            samples.add(new FsrsCalibrator.ReviewSample(3.0, 1.5, recalled));
        }
        FsrsCalibrateResultVO result = FsrsCalibrator.calibrate(samples);
        assertTrue(result.isCalibrated());
        assertTrue(result.getCalibratedLoss() <= result.getBaselineLoss() + 1e-6);
        assertTrue(result.getStabilityScaleFactor() >= 0.65 && result.getStabilityScaleFactor() <= 1.50);
        assertTrue(FsrsCalibrator.toWeightsJson(result.getStabilityScaleFactor()).contains("stabilityScale"));
    }

    @Test
    void examScorerHandlesSingleMultipleAndEssay() {
        assertEquals("AC", ExamPaperScorer.normalizeChoiceAnswer(" c, a, a "));

        BizExamQuestion q1 = new BizExamQuestion();
        q1.setQuestionId(1L);
        q1.setSubjectId(10L);
        q1.setQuestionType("SINGLE");
        q1.setAnswer("B");
        q1.setScore(new BigDecimal("2.00"));
        ExamPaperScorer.ScoreOutcome o1 = ExamPaperScorer.scoreQuestion(q1, "b");
        assertEquals(Integer.valueOf(1), o1.getIsCorrect());
        assertEquals(new BigDecimal("2.00"), o1.getScoreAwarded());

        BizExamQuestion q2 = new BizExamQuestion();
        q2.setQuestionId(2L);
        q2.setSubjectId(10L);
        q2.setQuestionType("MULTIPLE");
        q2.setAnswer("AC");
        q2.setScore(new BigDecimal("4.00"));
        ExamPaperScorer.ScoreOutcome o2 = ExamPaperScorer.scoreQuestion(q2, "CA");
        assertEquals(Integer.valueOf(1), o2.getIsCorrect());
        ExamPaperScorer.ScoreOutcome o2Wrong = ExamPaperScorer.scoreQuestion(q2, "A");
        assertEquals(Integer.valueOf(0), o2Wrong.getIsCorrect());

        BizExamQuestion q3 = new BizExamQuestion();
        q3.setQuestionId(3L);
        q3.setSubjectId(20L);
        q3.setQuestionType("ESSAY");
        q3.setAnswer("参考答案");
        q3.setScore(new BigDecimal("10.00"));
        ExamPaperScorer.ScoreOutcome o3 = ExamPaperScorer.scoreQuestion(q3, "我的作答");
        assertNull(o3.getIsCorrect());
        assertEquals(BigDecimal.ZERO, o3.getScoreAwarded());

        Map<Long, BizExamAnswer> ansMap = new HashMap<Long, BizExamAnswer>();
        BizExamAnswer a1 = new BizExamAnswer();
        a1.setIsCorrect(1);
        a1.setScoreAwarded(new BigDecimal("2.00"));
        ansMap.put(1L, a1);
        BizExamAnswer a2 = new BizExamAnswer();
        a2.setIsCorrect(0);
        a2.setScoreAwarded(BigDecimal.ZERO);
        ansMap.put(2L, a2);
        BizExamAnswer a3 = new BizExamAnswer();
        a3.setIsCorrect(null);
        a3.setScoreAwarded(BigDecimal.ZERO);
        ansMap.put(3L, a3);

        ExamReportVO report = new ExamReportVO();
        ExamPaperScorer.fillDiagnosis(report, Arrays.asList(q1, q2, q3), ansMap);
        assertEquals(new BigDecimal("2.00"), report.getObtainedScore());
        assertEquals(1, report.getCorrectCount());
        assertEquals(1, report.getWrongCount());
        assertEquals(1, report.getPendingEssayCount());
    }
}
