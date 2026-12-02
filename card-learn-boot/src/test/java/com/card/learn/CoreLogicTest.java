package com.card.learn;

import com.card.learn.module.incentive.service.impl.IncentiveServiceImpl;
import com.card.learn.module.learning.algorithm.SM2Algorithm;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Phase2 核心业务逻辑单元测试（不依赖 Spring 上下文 / 数据库）。
 * 覆盖：SM-2 间隔计算、等级计算边界、等级进度百分比钳位（修复 -50% 问题）。
 */
class CoreLogicTest {

    // ==================== SM-2 算法 ====================

    @Test
    void sm2_correctAnswer_expandsInterval() {
        // 首次正确：间隔 1 天，重复次数 +1
        SM2Algorithm.SM2Result first = SM2Algorithm.calculate(5, 2.5, 0, 0);
        assertEquals(1, first.getInterval());
        assertEquals(1, first.getRepetitions());

        // 第二次正确：间隔 6 天
        SM2Algorithm.SM2Result second = SM2Algorithm.calculate(5, first.getEaseFactor(), 1, 1);
        assertEquals(6, second.getInterval());
        assertEquals(2, second.getRepetitions());
    }

    @Test
    void sm2_fuzzyAnswer_resetsInterval() {
        // "模糊"映射 quality=2（<3），应重置间隔而非拉长（修复原 quality=3 被当成成功的问题）
        SM2Algorithm.SM2Result fuzzy = SM2Algorithm.calculate(2, 2.5, 3, 30);
        assertEquals(1, fuzzy.getInterval());
        assertEquals(0, fuzzy.getRepetitions());
        assertTrue(fuzzy.getEaseFactor() < 2.5);
    }

    @Test
    void sm2_easeFactor_neverBelowMin() {
        // quality=0 连续答错，EF 不低于 1.3
        SM2Algorithm.SM2Result r = SM2Algorithm.calculate(0, 1.3, 0, 1);
        assertTrue(r.getEaseFactor() >= 1.3);
    }

    // ==================== 等级计算 ====================

    @Test
    void level_calculate_boundaries() {
        assertEquals(1, IncentiveServiceImpl.calculateLevel(0));    // 新用户
        assertEquals(1, IncentiveServiceImpl.calculateLevel(99));   // 未达 100
        assertEquals(2, IncentiveServiceImpl.calculateLevel(100));
        assertEquals(3, IncentiveServiceImpl.calculateLevel(300));
        assertEquals(10, IncentiveServiceImpl.calculateLevel(4500));
        assertEquals(10, IncentiveServiceImpl.calculateLevel(99999));
    }

    // ==================== 等级进度百分比 ====================

    @Test
    void levelProgress_newUser_isZero_notNegative() {
        // 修复前：level=1, totalExp=0 取 LEVEL_EXP[1]=100 → -100/200 = -50%
        // 修复后：1-indexed，level=1 起点 0、下一级 100，totalExp=0 → 0%
        assertEquals(0.0, IncentiveServiceImpl.calculateLevelProgressPercent(1, 0));
        assertEquals(50.0, IncentiveServiceImpl.calculateLevelProgressPercent(1, 50)); // 本级区间 [0,100) 中点
    }

    @Test
    void levelProgress_midRange_correct() {
        // level=2 起点 100，下一级 300，range=200；totalExp=200 → 50%
        assertEquals(50.0, IncentiveServiceImpl.calculateLevelProgressPercent(2, 200));
        assertEquals(100.0, IncentiveServiceImpl.calculateLevelProgressPercent(2, 300));
    }

    @Test
    void levelProgress_clamped() {
        // 钳位到 [0,100]
        assertEquals(0.0, IncentiveServiceImpl.calculateLevelProgressPercent(3, 0));
        assertEquals(100.0, IncentiveServiceImpl.calculateLevelProgressPercent(3, 99999));
        assertEquals(100.0, IncentiveServiceImpl.calculateLevelProgressPercent(10, 5000)); // 满级
    }
}
