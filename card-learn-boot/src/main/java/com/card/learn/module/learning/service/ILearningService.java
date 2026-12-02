package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.dto.AdminReviewPlanQueryDTO;
import com.card.learn.module.learning.model.dto.DeviceRegisterDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.dto.SM2ReviewDTO;

import java.util.List;
import com.card.learn.module.learning.model.vo.AdminReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewResultVO;
import com.card.learn.module.learning.model.vo.SM2ProgressVO;
import com.card.learn.module.learning.model.vo.SubjectProgressVO;
import com.card.learn.module.learning.model.vo.UserStreakVO;

/**
 * 学习服务接口（SM-2、复习计划、统计）
 */
public interface ILearningService {

    /**
     * 获取用户SM-2进度
     */
    SM2ProgressVO getSM2Progress(Long userId, Long cardId);

    /**
     * 提交复习结果（客户端计算SM-2）
     */
    void submitReview(SM2ReviewDTO dto);

    /**
     * 简化复习提交（服务端计算SM-2，status自动映射quality）
     */
    ReviewResultVO submitSimpleReview(SimpleReviewDTO dto);

    /**
     * 获取复习计划
     */
    List<ReviewPlanVO> getReviewPlan(Long userId);

    /**
     * 获取科目进度（Java计算掌握度）
     */
    List<SubjectProgressVO> getSubjectProgress(Long userId);

    /**
     * 获取学习统计（Streak等）
     */
    UserStreakVO getLearningStats(Long userId);

    /**
     * 注册设备
     */
    void registerDevice(DeviceRegisterDTO dto);

    /**
     * 管理端：分页查询复习计划
     */
    Page<AdminReviewPlanVO> getAdminReviewPlan(AdminReviewPlanQueryDTO queryDTO);
}
