package com.card.learn.module.learning;

import com.card.learn.module.learning.algorithm.SmartReviewProgressUtil;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * SM-2 复习进度联动更新工具单元测试：
 * 覆盖 failStreak 递增/清零、lastQuality、lastReviewInterval 与 predictedForgetDate。
 */
class SmartReviewProgressUtilTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @Test
    void failQuality_incrementsFailStreak() {
        BizUserProgress progress = new BizUserProgress();
        progress.setFailStreak(1);

        SmartReviewProgressUtil.apply(progress, 2, 1, TODAY);

        assertEquals(2, progress.getFailStreak().intValue());
        assertEquals(2, progress.getLastQuality().intValue());
        assertEquals(1, progress.getLastReviewInterval().intValue());
    }

    @Test
    void failQuality_whenFailStreakNull_treatedAsZero() {
        BizUserProgress progress = new BizUserProgress();

        SmartReviewProgressUtil.apply(progress, 0, 1, TODAY);

        assertEquals(1, progress.getFailStreak().intValue());
        assertEquals(0, progress.getLastQuality().intValue());
    }

    @Test
    void passQuality_resetsFailStreak() {
        BizUserProgress progress = new BizUserProgress();
        progress.setFailStreak(3);

        SmartReviewProgressUtil.apply(progress, 3, 6, TODAY);

        assertEquals(0, progress.getFailStreak().intValue());
        assertEquals(3, progress.getLastQuality().intValue());
        assertEquals(6, progress.getLastReviewInterval().intValue());
    }

    @Test
    void predictedForgetDate_isIntervalTimes12AndAtLeastOneDay() {
        BizUserProgress progress = new BizUserProgress();
        SmartReviewProgressUtil.apply(progress, 5, 10, TODAY);
        assertEquals(TODAY.plusDays(12), progress.getPredictedForgetDate());

        BizUserProgress shortProgress = new BizUserProgress();
        SmartReviewProgressUtil.apply(shortProgress, 5, 1, TODAY);
        assertEquals(TODAY.plusDays(1), shortProgress.getPredictedForgetDate());

        BizUserProgress zeroProgress = new BizUserProgress();
        SmartReviewProgressUtil.apply(zeroProgress, 5, 0, TODAY);
        assertEquals(TODAY.plusDays(1), zeroProgress.getPredictedForgetDate());
    }

    @Test
    void nullArguments_areHandledSafely() {
        BizUserProgress progress = new BizUserProgress();
        SmartReviewProgressUtil.apply(progress, null, null, null);
        assertEquals(1, progress.getFailStreak().intValue());
        assertEquals(0, progress.getLastQuality().intValue());
        assertEquals(0, progress.getLastReviewInterval().intValue());
        assertEquals(LocalDate.now().plusDays(1), progress.getPredictedForgetDate());

        SmartReviewProgressUtil.apply(null, 5, 10, TODAY);
        assertNull(progress.getEaseFactor());
    }
}
