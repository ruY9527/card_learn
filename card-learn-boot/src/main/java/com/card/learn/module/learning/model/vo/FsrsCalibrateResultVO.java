package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * FSRS 个性化权重校准结果 VO（v2.0）
 */
@Data
public class FsrsCalibrateResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 是否执行了有效校准并保存 */
    private boolean calibrated;

    /** 有效复习样本数 */
    private int sampleCount;

    /** 触发校准所需的最小样本数 */
    private int minRequiredSamples;

    /** 估算的实际记忆保留率（0-100%） */
    private double observedRetentionPercent;

    /** 校准前默认系数下的 Brier 误差（越小越好） */
    private double baselineLoss;

    /** 校准后的 Brier 误差 */
    private double calibratedLoss;

    /** 校准得到的稳定性缩放系数（0.65-1.50） */
    private double stabilityScaleFactor;

    /** 校准时间 */
    private LocalDateTime calibratedAt;

    /** 说明文案 */
    private String message;
}
