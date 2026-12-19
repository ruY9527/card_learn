package com.card.learn.module.learning.algorithm;

import com.card.learn.module.learning.model.entity.BizUserProgress;

/**
 * 存量 SM-2 进度向 FSRS-4.5 无损平滑迁移器（v1.9，纯无状态工具）
 */
public final class Sm2ToFsrsMigrator {

    private Sm2ToFsrsMigrator() {
    }

    /**
     * 若 progress 尚未初始化 FSRS 字段，基于现有 SM-2 的 easeFactor / intervalDays / repetitions 估算初始 S/D
     *
     * @return true 表示执行了初始化填充；false 表示已有 FSRS 数据无需改动
     */
    public static boolean populateIfMissing(BizUserProgress progress) {
        if (progress == null) {
            return false;
        }
        if (progress.getFsrsStability() != null && progress.getFsrsStability() > 0.0
                && progress.getFsrsDifficulty() != null && progress.getFsrsDifficulty() > 0.0) {
            return false;
        }
        double ef = progress.getEaseFactor() != null ? progress.getEaseFactor() : 2.5;
        int reps = progress.getRepetitions() != null ? progress.getRepetitions() : 0;
        int interval = progress.getIntervalDays() != null ? progress.getIntervalDays() : 1;

        // 难度估算：EF=2.5 -> D≈4.6；EF=1.3 -> D=10.0；EF=3.0 -> D≈2.35
        double estimatedD = Math.max(FsrsAlgorithm.MIN_DIFFICULTY,
                Math.min(FsrsAlgorithm.MAX_DIFFICULTY, 10.0 - (ef - 1.3) * 4.5));
        double estimatedS;
        String state;
        if (reps <= 0) {
            int grade = FsrsAlgorithm.toGrade(progress.getStatus(), progress.getLastQuality());
            FsrsAlgorithm.FsrsResult init = FsrsAlgorithm.review(null, null, 0.0, grade, FsrsAlgorithm.DEFAULT_RETENTION);
            estimatedS = init.getStability();
            state = init.getNextState();
        } else {
            estimatedS = Math.max(0.5, interval);
            state = "REVIEW";
        }

        progress.setFsrsStability(Math.round(estimatedS * 100.0) / 100.0);
        progress.setFsrsDifficulty(Math.round(estimatedD * 100.0) / 100.0);
        progress.setFsrsState(state);
        if (progress.getLastReviewTime() == null) {
            progress.setLastReviewTime(progress.getUpdateTime());
        }
        return true;
    }

    /**
     * 创建不修改原实体的 BizUserProgress 只读快照，并自动补全缺失的 FSRS 估算字段
     */
    public static BizUserProgress snapshotWithFsrs(BizUserProgress source) {
        if (source == null) {
            return null;
        }
        BizUserProgress copy = new BizUserProgress();
        copy.setEaseFactor(source.getEaseFactor());
        copy.setRepetitions(source.getRepetitions());
        copy.setIntervalDays(source.getIntervalDays());
        copy.setStatus(source.getStatus());
        copy.setLastQuality(source.getLastQuality());
        copy.setFsrsStability(source.getFsrsStability());
        copy.setFsrsDifficulty(source.getFsrsDifficulty());
        copy.setFsrsState(source.getFsrsState());
        copy.setLastReviewTime(source.getLastReviewTime());
        copy.setUpdateTime(source.getUpdateTime());
        populateIfMissing(copy);
        return copy;
    }
}
