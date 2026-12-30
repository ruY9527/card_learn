package com.card.learn.module.content.service;

import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.model.dto.MergeDuplicateCardsDTO;
import com.card.learn.module.content.model.vo.CardQualityIssueVO;
import com.card.learn.module.content.model.vo.CardQualityReportVO;

import java.util.Map;

/**
 * 存量题库健康度巡检服务（v1.7 Phase 4，v6.7 增加扩展资料死链巡检）
 */
public interface ICardQualityService {

    /** 生成科目或全库健康度报告 */
    CardQualityReportVO getHealthReport(Long subjectId);

    /** 分页查询问题卡片 */
    PageResultVO<CardQualityIssueVO> pageIssues(Long subjectId, String issueType, int pageNum, int pageSize);

    /** 事务合并重复卡片（合并标签与扩展资料并逻辑删除冗余卡） */
    int mergeDuplicates(MergeDuplicateCardsDTO dto);

    /** 批量探测扩展资料外链连通性并更新 link_status */
    Map<String, Object> checkResourceLinks(Long subjectId, Integer maxCheck);
}
