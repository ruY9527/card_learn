package com.card.learn.module.ops.service;

import com.card.learn.module.ops.model.vo.OpsOverviewVO;
import com.card.learn.module.ops.model.vo.RateLimitStatusVO;
import com.card.learn.module.ops.model.vo.SlowApiVO;

import java.util.List;

/**
 * 运营可观测总览服务（v3.0 / v3.1，仅管理员访问）
 */
public interface IOpsOverviewService {

    OpsOverviewVO getOverview();

    List<SlowApiVO> getSlowApis(int limit);

    RateLimitStatusVO getRateLimitStatus();
}
