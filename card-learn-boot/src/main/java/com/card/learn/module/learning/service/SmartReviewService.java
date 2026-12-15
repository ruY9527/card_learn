package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.SmartReviewProfileUpdateDTO;
import com.card.learn.module.learning.model.dto.SmartReviewRebalanceDTO;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.DailyLoadVO;
import com.card.learn.module.learning.model.vo.LearningProfileVO;
import com.card.learn.module.learning.model.vo.SmartReviewQueueVO;

import java.util.List;

/**
 * 智能复习服务（队列、顺延分散、学习画像）
 */
public interface SmartReviewService {

    /**
     * 获取今日智能复习队列（按四维优先级排序，推荐 Top dailyCap）
     */
    SmartReviewQueueVO getQueue(Long userId);

    /**
     * 一键顺延分散超载复习卡片，返回分散后的每日负荷预览
     */
    List<DailyLoadVO> rebalance(Long userId, SmartReviewRebalanceDTO dto);

    /**
     * 查询用户学习习惯画像与提醒偏好（懒初始化默认画像）
     */
    LearningProfileVO getProfile(Long userId);

    /**
     * 更新用户学习习惯画像与提醒偏好
     */
    LearningProfileVO updateProfile(Long userId, SmartReviewProfileUpdateDTO dto);

    /**
     * 获取（或懒初始化）用户画像实体（提醒调度复用）
     */
    BizUserLearningProfile getOrInitProfile(Long userId);

    /**
     * 解析用户当前生效的每日复习上限
     */
    int resolveDailyCap(Long userId);

    /**
     * 统计用户截至今日结束的待复习卡片数
     */
    int countDueToday(Long userId);
}
