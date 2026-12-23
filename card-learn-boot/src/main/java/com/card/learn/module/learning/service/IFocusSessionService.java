package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.FocusFinishDTO;
import com.card.learn.module.learning.model.dto.FocusStartDTO;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.vo.FocusSummaryVO;

import java.util.Map;

/**
 * 沉浸式专注番茄钟会话服务（v2.9）
 */
public interface IFocusSessionService {

    /** 开始一段专注会话 */
    BizFocusSession start(Long userId, FocusStartDTO dto);

    /** 结束专注会话，满足时长≥10分钟且每日≤4次时幂等发放经验 */
    Map<String, Object> finish(Long userId, Long sessionId, FocusFinishDTO dto);

    /** 查询个人专注统计概览 */
    FocusSummaryVO summary(Long userId);
}
