package com.card.learn.module.ops.service;

import com.card.learn.module.ops.model.vo.OpsOverviewVO;

/**
 * 运营可观测总览服务（v3.0，仅管理员访问）
 */
public interface IOpsOverviewService {

    OpsOverviewVO getOverview();
}
