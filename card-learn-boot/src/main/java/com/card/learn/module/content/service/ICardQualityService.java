package com.card.learn.module.content.service;

import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.model.dto.MergeDuplicateCardsDTO;
import com.card.learn.module.content.model.vo.CardQualityIssueVO;
import com.card.learn.module.content.model.vo.CardQualityReportVO;

/**
 * 存量题库健康度巡检服务（v1.7 Phase 4）
 */
public interface ICardQualityService {

    /** 生成科目或全库健康度报告 */
    CardQualityReportVO getHealthReport(Long subjectId);

    /** 分页查询问题卡片 */
    PageResultVO<CardQualityIssueVO> pageIssues(Long subjectId, String issueType, int pageNum, int pageSize);

    /** 事务合并重复卡片（合并标签并逻辑删除冗余卡） */
    int mergeDuplicates(MergeDuplicateCardsDTO dto);
}
