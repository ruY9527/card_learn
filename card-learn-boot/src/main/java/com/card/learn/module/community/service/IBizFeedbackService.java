package com.card.learn.module.community.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.community.model.dto.FeedbackQueryDTO;
import com.card.learn.module.community.model.dto.UserFeedbackQueryDTO;
import com.card.learn.module.community.model.entity.BizFeedback;
import com.card.learn.module.community.model.vo.BizFeedbackVO;
import com.card.learn.module.community.model.vo.FeedbackVO;

/**
 * 用户反馈Service
 */
public interface IBizFeedbackService extends IService<BizFeedback> {

    /**
     * 分页查询反馈（关联用户和卡片信息）
     */
    Page<FeedbackVO> pageFeedback(FeedbackQueryDTO queryDTO);

    /**
     * 处理反馈（更新状态和回复）
     */
    void processFeedback(Long id, String status, String adminReply);

    /**
     * 获取用户提交的反馈列表
     */
    Page<BizFeedback> pageUserFeedback(UserFeedbackQueryDTO queryDTO);

    /**
     * 获取用户提交的反馈VO列表（对外返回用，避免直接暴露实体）
     */
    Page<BizFeedbackVO> pageUserFeedbackVOs(UserFeedbackQueryDTO queryDTO);

    /**
     * 根据主键查询反馈VO（对外返回用，避免直接暴露实体）
     */
    BizFeedbackVO getFeedbackVOById(Long id);

    /**
     * 统计待处理反馈数量
     */
    long getPendingCount();

}
