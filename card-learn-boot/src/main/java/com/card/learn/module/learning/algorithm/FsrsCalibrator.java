package com.card.learn.module.learning.algorithm;

import com.card.learn.module.learning.model.vo.FsrsCalibrateResultVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * FSRS 轻量个性化校准器（v2.0）
 *
 * <p>纯 Java 计算，无外部依赖：基于用户历史复习样本（间隔天数 + 是否回忆成功），
 * 通过一维网格搜索寻找使预测可提取性 R(t, S*scale) Brier 误差最小化的稳定性缩放系数。</p>
 */
public final class FsrsCalibrator {

    public static final int MIN_REQUIRED_SAMPLES = 100;
    private static final double MIN_SCALE = 0.65;
    private static final double MAX_SCALE = 1.50;
    private static final double STEP = 0.05;

    private FsrsCalibrator() {
    }

    /** 单条有效复习观测样本 */
    public static final class ReviewSample {
        private final double elapsedDays;
        private final double baseStability;
        private final boolean recalled;

        public ReviewSample(double elapsedDays, double baseStability, boolean recalled) {
            this.elapsedDays = Math.max(0.0, elapsedDays);
            this.baseStability = Math.max(0.1, baseStability);
            this.recalled = recalled;
        }

        public double getElapsedDays() {
            return elapsedDays;
        }

        public double getBaseStability() {
            return baseStability;
        }

        public boolean isRecalled() {
            return recalled;
        }
    }

    public static FsrsCalibrateResultVO calibrate(List<ReviewSample> samples) {
        FsrsCalibrateResultVO vo = new FsrsCalibrateResultVO();
        int count = samples == null ? 0 : samples.size();
        vo.setSampleCount(count);
        vo.setMinRequiredSamples(MIN_REQUIRED_SAMPLES);

        if (count < MIN_REQUIRED_SAMPLES) {
            vo.setCalibrated(false);
            vo.setStabilityScaleFactor(1.0);
            vo.setMessage("有效复习样本不足 " + MIN_REQUIRED_SAMPLES + " 条，仍继续使用默认 FSRS-4.5 权重");
            return vo;
        }

        int recalledCount = 0;
        for (ReviewSample s : samples) {
            if (s.isRecalled()) {
                recalledCount++;
            }
        }
        vo.setObservedRetentionPercent(round1((recalledCount * 100.0) / count));

        double baselineLoss = brierLoss(samples, 1.0);
        double bestScale = 1.0;
        double bestLoss = baselineLoss;

        for (double scale = MIN_SCALE; scale <= MAX_SCALE + 1e-9; scale += STEP) {
            double clamped = round2(Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale)));
            double loss = brierLoss(samples, clamped);
            if (loss < bestLoss - 1e-6) {
                bestLoss = loss;
                bestScale = clamped;
            }
        }

        vo.setBaselineLoss(round4(baselineLoss));
        vo.setCalibratedLoss(round4(bestLoss));
        vo.setStabilityScaleFactor(bestScale);
        vo.setCalibrated(true);
        vo.setCalibratedAt(LocalDateTime.now());
        vo.setMessage(bestScale == 1.0
                ? "当前默认 FSRS 权重已最贴合你的记忆曲线"
                : "已根据 " + count + " 条复习记录完成校准，稳定性缩放系数为 " + bestScale);
        return vo;
    }

    /** 将校准系数打包为轻量 JSON，兼容后续多参数扩展 */
    public static String toWeightsJson(double stabilityScaleFactor) {
        double clamped = round2(Math.max(MIN_SCALE, Math.min(MAX_SCALE, stabilityScaleFactor)));
        return "{\"version\":\"fsrs-4.5-calibrated\",\"stabilityScale\":" + clamped + "}";
    }

    private static double brierLoss(List<ReviewSample> samples, double scale) {
        double sum = 0.0;
        for (ReviewSample s : samples) {
            double predicted = FsrsAlgorithm.retrievability(s.getElapsedDays(), s.getBaseStability() * scale);
            double actual = s.isRecalled() ? 1.0 : 0.0;
            double diff = predicted - actual;
            sum += diff * diff;
        }
        return sum / samples.size();
    }

    private static double round1(double v) {
        return com.card.learn.common.util.TextFormatUtil.round1(v);
    }

    private static double round2(double v) {
        return com.card.learn.common.util.TextFormatUtil.round2(v);
    }

    private static double round4(double v) {
        return com.card.learn.common.util.TextFormatUtil.round4(v);
    }
}
