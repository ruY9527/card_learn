package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.RoadmapCreateDTO;
import com.card.learn.module.learning.model.dto.RoadmapReplanDTO;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;
import com.card.learn.module.learning.model.vo.RoadmapTodayVO;

/**
 * 自适应备考路线图服务（v1.9 Phase 3）
 */
public interface IStudyRoadmapService {

    /** 创建或替换当前活跃备考路线图 */
    RoadmapDetailVO createRoadmap(Long userId, RoadmapCreateDTO dto);

    /** 查询当前活跃路线图及实时进度偏差 */
    RoadmapDetailVO getActiveRoadmap(Long userId);

    /** 获取今日备考统一执行清单（今日新学 + 今日到期复习） */
    RoadmapTodayVO getTodayTasks(Long userId);

    /** 按剩余天数与未学卡片一键动态重排 */
    RoadmapDetailVO replanActiveRoadmap(Long userId, RoadmapReplanDTO dto);

    /** 删除/归档个人路线图 */
    void deleteRoadmap(Long userId, Long roadmapId);
}
