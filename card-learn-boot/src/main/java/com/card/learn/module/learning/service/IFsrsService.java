package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.FsrsSettingsDTO;
import com.card.learn.module.learning.model.vo.FsrsCalibrateResultVO;
import com.card.learn.module.learning.model.vo.FsrsCardPreviewVO;
import com.card.learn.module.learning.model.vo.FsrsForecastVO;
import com.card.learn.module.learning.model.vo.FsrsMigrateResultVO;
import com.card.learn.module.learning.model.vo.FsrsSettingsVO;

/**
 * FSRS-4.5 记忆状态预览、负荷模拟与配置服务（v1.9 Phase 2）
 */
public interface IFsrsService {

    /** 预览单张卡片 4 档评分对应的预计下次复习间隔 */
    FsrsCardPreviewVO previewCard(Long userId, Long cardId);

    /** 预测未来 N 天复习负荷与保留率曲线（支持模拟不同目标保留率） */
    FsrsForecastVO forecastRetention(Long userId, Integer days, Double simulateRetention);

    /** 一键将存量 SM-2 进度迁移至 FSRS 并切换算法 */
    FsrsMigrateResultVO migrateAndEnable(Long userId, FsrsSettingsDTO dto);

    /** 获取当前用户记忆算法设置 */
    FsrsSettingsVO getSettings(Long userId);

    /** 更新当前用户记忆算法设置 */
    FsrsSettingsVO updateSettings(Long userId, FsrsSettingsDTO dto);

    /** 基于当前用户历史复习记录校准 FSRS 稳定性缩放参数（v2.0） */
    FsrsCalibrateResultVO calibrate(Long userId);
}
