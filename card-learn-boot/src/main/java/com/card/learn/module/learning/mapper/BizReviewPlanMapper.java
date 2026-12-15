package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.entity.BizReviewPlan;
import com.card.learn.module.learning.model.vo.AdminReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewPlanVO;
import com.card.learn.module.learning.model.vo.SubjectMasteryVO;
import com.card.learn.module.learning.model.vo.SubjectStatusCountVO;
import com.card.learn.module.learning.model.vo.SubjectTotalVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 复习计划Mapper
 */
@Mapper
public interface BizReviewPlanMapper extends BaseMapper<BizReviewPlan> {

    /**
     * 获取用户复习计划（带卡片信息）
     */
    List<ReviewPlanVO> selectReviewPlan(@Param("userId") Long userId, @Param("startDate") LocalDate startDate);

    /**
     * 管理端：分页查询所有用户的复习计划
     */
    Page<AdminReviewPlanVO> selectAdminReviewPlan(Page<AdminReviewPlanVO> page,
                                                    @Param("userId") Long userId,
                                                    @Param("status") String status,
                                                    @Param("scheduledDateStart") String scheduledDateStart,
                                                    @Param("scheduledDateEnd") String scheduledDateEnd);

    /**
     * 各科目卡片总数
     */
    List<SubjectTotalVO> selectSubjectCardTotals();

    /**
     * 各科目各状态进度数
     */
    List<SubjectStatusCountVO> selectSubjectStatusCounts(@Param("userId") Long userId);

    BizReviewPlan selectPendingByUserAndCard(@Param("userId") Long userId, @Param("cardId") Long cardId);

    BizReviewPlan selectLatestPendingByUserAndCard(@Param("userId") Long userId, @Param("cardId") Long cardId);

    /**
     * 批量完成用户某卡片的所有待复习计划（解决并发重复 pending 滞留）
     */
    int completePendingByUserAndCard(@Param("userId") Long userId, @Param("cardId") Long cardId,
                                     @Param("now") LocalDateTime now, @Param("quality") Integer quality);

    /**
     * 更新用户某卡片待复习计划的计划日期（一键顺延分散）
     */
    int updateScheduledDateByUserAndCard(@Param("userId") Long userId, @Param("cardId") Long cardId,
                                         @Param("scheduledDate") LocalDate scheduledDate);
}
