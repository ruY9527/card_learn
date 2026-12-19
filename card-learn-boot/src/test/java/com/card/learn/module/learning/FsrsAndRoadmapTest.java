package com.card.learn.module.learning;

import com.card.learn.common.constant.MilestoneStatus;
import com.card.learn.module.learning.algorithm.FsrsAlgorithm;
import com.card.learn.module.learning.algorithm.Sm2ToFsrsMigrator;
import com.card.learn.module.learning.mapper.BizStudyHistoryMapper;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.FsrsCardPreviewVO;
import com.card.learn.module.learning.model.vo.FsrsForecastVO;
import com.card.learn.module.learning.roadmap.AdaptiveRoadmapPlanner;
import com.card.learn.module.learning.service.impl.FsrsServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * v1.9 核心单元测试：FSRS-4.5 数学引擎 + SM-2 无损迁移 + 负荷模拟 + 自适应备考路线图
 */
class FsrsAndRoadmapTest {

    @Test
    void fsrsAlgorithmFollowsForgettingCurveAndIntervalMonotonicity() {
        // 遗忘曲线随时间严格递减
        double r1 = FsrsAlgorithm.retrievability(1.0, 5.0);
        double r5 = FsrsAlgorithm.retrievability(5.0, 5.0);
        double r20 = FsrsAlgorithm.retrievability(20.0, 5.0);
        assertTrue(r1 > r5 && r5 > r20 && r20 > 0.0);

        // 目标保留率越高，下次最优间隔越短
        int int85 = FsrsAlgorithm.nextInterval(10.0, 0.85);
        int int90 = FsrsAlgorithm.nextInterval(10.0, 0.90);
        int int95 = FsrsAlgorithm.nextInterval(10.0, 0.95);
        assertTrue(int85 > int90 && int90 > int95);

        // 首次 4 档初始化：Easy 间隔 > Good > Hard >= Again
        FsrsAlgorithm.FsrsResult again = FsrsAlgorithm.review(null, null, 0.0, 1, 0.90);
        FsrsAlgorithm.FsrsResult good = FsrsAlgorithm.review(null, null, 0.0, 3, 0.90);
        FsrsAlgorithm.FsrsResult easy = FsrsAlgorithm.review(null, null, 0.0, 4, 0.90);
        assertEquals(1, again.getIntervalDays());
        assertTrue(easy.getIntervalDays() > good.getIntervalDays());

        // 后续复习 Again 必须衰减且不超过原稳定性；Good 必须增长稳定性；Difficulty 严格在 [1, 10]
        FsrsAlgorithm.FsrsResult lapsed = FsrsAlgorithm.review(12.0, 5.0, 10.0, 1, 0.90);
        assertTrue(lapsed.getStability() <= 12.0);
        assertEquals("RELEARNING", lapsed.getNextState());
        assertTrue(lapsed.getDifficulty() >= 1.0 && lapsed.getDifficulty() <= 10.0);

        FsrsAlgorithm.FsrsResult remembered = FsrsAlgorithm.review(12.0, 5.0, 10.0, 3, 0.90);
        assertTrue(remembered.getStability() > 12.0);
        assertEquals("REVIEW", remembered.getNextState());
    }

    @Test
    void sm2ToFsrsMigratorPopulatesWithoutOverwritingExisting() {
        BizUserProgress p = new BizUserProgress();
        p.setEaseFactor(2.5);
        p.setRepetitions(3);
        p.setIntervalDays(14);
        p.setUpdateTime(LocalDateTime.now().minusDays(3));

        assertTrue(Sm2ToFsrsMigrator.populateIfMissing(p));
        assertEquals(14.0, p.getFsrsStability());
        assertEquals("REVIEW", p.getFsrsState());
        assertTrue(p.getFsrsDifficulty() >= 1.0 && p.getFsrsDifficulty() <= 10.0);

        // 已有 FSRS 字段时幂等跳过
        assertFalse(Sm2ToFsrsMigrator.populateIfMissing(p));
    }

    @Test
    void fsrsServiceProvidesFourGradePreviewAndRetentionForecast() {
        BizUserProgressMapper progressMapper = Mockito.mock(BizUserProgressMapper.class);
        BizUserLearningProfileMapper profileMapper = Mockito.mock(BizUserLearningProfileMapper.class);

        BizUserLearningProfile profile = new BizUserLearningProfile();
        profile.setUserId(1L);
        profile.setSchedulerAlgorithm("FSRS");
        profile.setDesiredRetention(0.90);
        when(profileMapper.selectOne(any())).thenReturn(profile);

        BizUserProgress p = new BizUserProgress();
        p.setUserId(1L);
        p.setCardId(10L);
        p.setFsrsStability(8.0);
        p.setFsrsDifficulty(5.0);
        p.setFsrsState("REVIEW");
        p.setLastReviewTime(LocalDateTime.now().minusDays(4));
        when(progressMapper.selectByUserIdAndCardId(1L, 10L)).thenReturn(p);
        when(progressMapper.selectList(any())).thenReturn(Collections.singletonList(p));

        FsrsServiceImpl service = new FsrsServiceImpl(progressMapper, profileMapper,
                org.mockito.Mockito.mock(BizStudyHistoryMapper.class));
        FsrsCardPreviewVO preview = service.previewCard(1L, 10L);
        assertEquals(4, preview.getOptions().size());
        assertTrue(preview.getCurrentRetrievabilityPercent() > 0.0 && preview.getCurrentRetrievabilityPercent() <= 100.0);

        FsrsForecastVO forecast = service.forecastRetention(1L, 14, 0.93);
        assertEquals(14, forecast.getDailyItems().size());
        assertEquals(0.93, forecast.getSimulatedRetention());
    }

    @Test
    void adaptiveRoadmapPlannerSplitsWeeksDetectsOverloadAndPace() {
        LocalDate today = LocalDate.of(2026, 12, 17);
        LocalDate examDate = today.plusDays(42); // 扣除 14 天冲刺留白 -> 28 天 -> 4 周
        List<AdaptiveRoadmapPlanner.ChapterBucket> buckets = Arrays.asList(
                new AdaptiveRoadmapPlanner.ChapterBucket(1L, 101L, "第一章 绪论", 30),
                new AdaptiveRoadmapPlanner.ChapterBucket(1L, 102L, "第二章 线性表", 60),
                new AdaptiveRoadmapPlanner.ChapterBucket(1L, 103L, "第三章 树", 50)
        );

        // 总 140 张，每日 20 张 * 28 天 = 560 容量 -> 不超载
        AdaptiveRoadmapPlanner.PlanOutput okPlan = AdaptiveRoadmapPlanner.buildPlan(today, examDate, 14, 20, buckets);
        assertEquals(28, okPlan.getEffectiveDays());
        assertEquals(4, okPlan.getTotalWeeks());
        assertFalse(okPlan.isOverloaded());
        assertFalse(okPlan.getMilestones().isEmpty());

        // 若每日仅 5 张 -> 5 * 28 = 140（刚好不超载）；每日 5 张但总 300 张则超载并给出建议配额
        List<AdaptiveRoadmapPlanner.ChapterBucket> heavy = Collections.singletonList(
                new AdaptiveRoadmapPlanner.ChapterBucket(1L, 101L, "综合大章", 300));
        AdaptiveRoadmapPlanner.PlanOutput heavyPlan = AdaptiveRoadmapPlanner.buildPlan(today, examDate, 14, 5, heavy);
        assertTrue(heavyPlan.isOverloaded());
        assertTrue(heavyPlan.getSuggestedDailyNewCards() >= 11);

        // 进度偏差判定
        assertEquals(MilestoneStatus.COMPLETED,
                AdaptiveRoadmapPlanner.evaluateStatus(today, today.minusDays(2), today.plusDays(4), 20, 20));
        assertEquals(MilestoneStatus.BEHIND,
                AdaptiveRoadmapPlanner.evaluateStatus(today, today.minusDays(6), today.minusDays(1), 20, 5));
        assertEquals(MilestoneStatus.ON_TRACK,
                AdaptiveRoadmapPlanner.evaluateStatus(today, today.minusDays(2), today.plusDays(4), 20, 10));
    }
}
