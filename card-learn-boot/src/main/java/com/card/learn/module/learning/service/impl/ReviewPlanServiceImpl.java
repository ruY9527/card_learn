package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.module.learning.model.dto.AdminReviewPlanQueryDTO;
import com.card.learn.module.learning.model.entity.BizReviewPlan;
import com.card.learn.module.learning.mapper.BizReviewPlanMapper;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.ReviewPlanService;
import com.card.learn.module.learning.model.vo.AdminReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewPlanVO;
import com.card.learn.module.learning.model.vo.SubjectStatusCountVO;
import com.card.learn.module.learning.model.vo.SubjectTotalVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 复习计划服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewPlanServiceImpl implements ReviewPlanService {

    /** 状态：模糊 */
    private static final int STATUS_MIXED = 1;

    /** 状态：掌握 */
    private static final int STATUS_MASTERED = com.card.learn.common.constant.StudyStatus.MASTERED.getCode();

    private final BizReviewPlanMapper reviewPlanMapper;

    private final IBizStudyHistoryService studyHistoryService;

    @Override
    public List<ReviewPlanVO> getReviewPlan(Long userId) {
        List<ReviewPlanVO> plans = reviewPlanMapper.selectReviewPlan(userId, LocalDate.now());
        if (plans == null || plans.isEmpty()) {
            return new ArrayList<>();
        }

        // 按 cardId 去重，保留 scheduledDate 最早的
        Map<Long, ReviewPlanVO> dedupMap = new LinkedHashMap<>();
        for (ReviewPlanVO plan : plans) {
            dedupMap.putIfAbsent(plan.getCardId(), plan);
        }
        List<ReviewPlanVO> deduped = new ArrayList<>(dedupMap.values());

        // 批量查询学习次数，避免逐卡查询
        List<Long> cardIds = new ArrayList<>();
        for (ReviewPlanVO plan : deduped) {
            cardIds.add(plan.getCardId());
        }
        Map<Long, Integer> countMap = studyHistoryService.batchGetStudyCount(userId, cardIds);
        for (ReviewPlanVO plan : deduped) {
            Integer count = countMap.get(plan.getCardId());
            plan.setStudyCount(count != null ? count : 0);
        }

        return deduped;
    }

    @Override
    public Page<AdminReviewPlanVO> getAdminReviewPlan(AdminReviewPlanQueryDTO queryDTO) {
        Page<AdminReviewPlanVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        Page<AdminReviewPlanVO> result = reviewPlanMapper.selectAdminReviewPlan(page, queryDTO.getUserId(),
                queryDTO.getStatus(), queryDTO.getScheduledDateStart(), queryDTO.getScheduledDateEnd());
        if (result == null || result.getRecords() == null || result.getRecords().isEmpty()) {
            return result;
        }

        // 按 userId+cardId 去重，保留 scheduledDate 最新的（SQL 已按 scheduledDate DESC 排序）
        Map<String, AdminReviewPlanVO> dedupMap = new LinkedHashMap<>();
        for (AdminReviewPlanVO vo : result.getRecords()) {
            String key = vo.getUserId() + "_" + vo.getCardId();
            dedupMap.putIfAbsent(key, vo);
        }
        List<AdminReviewPlanVO> deduped = new ArrayList<>(dedupMap.values());

        // 批量查询学习次数（按用户分组，避免逐条查询）
        Map<Long, List<Long>> userCardMap = new HashMap<>();
        for (AdminReviewPlanVO vo : deduped) {
            List<Long> cardIds = userCardMap.get(vo.getUserId());
            if (cardIds == null) {
                cardIds = new ArrayList<>();
                userCardMap.put(vo.getUserId(), cardIds);
            }
            cardIds.add(vo.getCardId());
        }
        for (Map.Entry<Long, List<Long>> entry : userCardMap.entrySet()) {
            Map<Long, Integer> countMap = studyHistoryService.batchGetStudyCount(entry.getKey(), entry.getValue());
            for (AdminReviewPlanVO vo : deduped) {
                if (entry.getKey().equals(vo.getUserId())) {
                    Integer count = countMap.get(vo.getCardId());
                    vo.setStudyCount(count != null ? count : 0);
                }
            }
        }

        result.setRecords(deduped);
        // 不要用页内去重后的 deduped.size() 覆盖分页 total：total 是全量记录数，覆盖会导致分页总数错乱
        return result;
    }

    @Override
    public void completePending(Long userId, Long cardId, Integer quality) {
        reviewPlanMapper.completePendingByUserAndCard(userId, cardId, LocalDateTime.now(), quality);
    }

    @Override
    public void createNextPlan(Long userId, Long cardId, LocalDateTime nextReviewTime) {
        BizReviewPlan newPlan = new BizReviewPlan();
        newPlan.setUserId(userId);
        newPlan.setCardId(cardId);
        newPlan.setScheduledDate(nextReviewTime.toLocalDate());
        newPlan.setStatus(AppConstants.REVIEW_PLAN_PENDING);
        reviewPlanMapper.insert(newPlan);
    }

    @Override
    public List<SubjectTotalVO> listSubjectTotals() {
        return reviewPlanMapper.selectSubjectCardTotals();
    }

    @Override
    public List<SubjectStatusCountVO> listSubjectStatusCounts(Long userId) {
        return reviewPlanMapper.selectSubjectStatusCounts(userId);
    }
}
