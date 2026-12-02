package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.dto.AdminReviewPlanQueryDTO;
import com.card.learn.module.learning.model.vo.AdminReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewPlanVO;
import com.card.learn.module.learning.model.vo.SubjectStatusCountVO;
import com.card.learn.module.learning.model.vo.SubjectTotalVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 复习计划服务
 */
public interface ReviewPlanService {

    /**
     * 获取用户今日待复习计划（按卡片去重，附带学习次数）
     *
     * @param userId 用户ID
     * @return 复习计划列表
     */
    List<ReviewPlanVO> getReviewPlan(Long userId);

    /**
     * 管理端分页查询全部用户的复习计划
     *
     * @param queryDTO 查询条件
     * @return 分页结果
     */
    Page<AdminReviewPlanVO> getAdminReviewPlan(AdminReviewPlanQueryDTO queryDTO);

    /**
     * 完成用户某卡片的全部待复习计划
     *
     * @param userId  用户ID
     * @param cardId  卡片ID
     * @param quality SM-2 质量分
     */
    void completePending(Long userId, Long cardId, Integer quality);

    /**
     * 为下一次复习创建计划
     *
     * @param userId         用户ID
     * @param cardId         卡片ID
     * @param nextReviewTime 下次复习时间
     */
    void createNextPlan(Long userId, Long cardId, LocalDateTime nextReviewTime);

    /**
     * 各科目卡片总数（含专业信息）
     *
     * @return 科目总数列表
     */
    List<SubjectTotalVO> listSubjectTotals();

    /**
     * 各科目各状态进度数
     *
     * @param userId 用户ID
     * @return 科目状态计数列表
     */
    List<SubjectStatusCountVO> listSubjectStatusCounts(Long userId);
}
