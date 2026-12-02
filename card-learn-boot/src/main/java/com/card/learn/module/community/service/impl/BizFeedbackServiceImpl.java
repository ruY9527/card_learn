package com.card.learn.module.community.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.community.model.dto.FeedbackQueryDTO;
import com.card.learn.module.community.model.dto.UserFeedbackQueryDTO;
import com.card.learn.module.community.model.entity.BizFeedback;
import com.card.learn.module.community.model.vo.BizFeedbackVO;
import com.card.learn.module.community.mapper.BizFeedbackMapper;
import com.card.learn.module.community.service.IBizFeedbackService;
import com.card.learn.module.community.model.vo.FeedbackVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 用户反馈Service实现
 */
@Service
public class BizFeedbackServiceImpl extends ServiceImpl<BizFeedbackMapper, BizFeedback> implements IBizFeedbackService {

    private static final String STATUS_PENDING = "0";

    @Override
    public Page<FeedbackVO> pageFeedback(FeedbackQueryDTO queryDTO) {
        Page<FeedbackVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return baseMapper.selectFeedbackWithDetails(page, queryDTO.getType(), queryDTO.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processFeedback(Long id, String status, String adminReply) {
        BizFeedback feedback = getById(id);
        if (feedback != null) {
            feedback.setStatus(status);
            feedback.setAdminReply(adminReply);
            feedback.setUpdateTime(LocalDateTime.now());
            updateById(feedback);
        }
    }

    @Override
    public Page<BizFeedback> pageUserFeedback(UserFeedbackQueryDTO queryDTO) {
        Page<BizFeedback> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return baseMapper.selectPageByUserId(page, queryDTO.getUserId());
    }

    @Override
    public Page<BizFeedbackVO> pageUserFeedbackVOs(UserFeedbackQueryDTO queryDTO) {
        Page<BizFeedback> feedbackPage = pageUserFeedback(queryDTO);
        Page<BizFeedbackVO> voPage = new Page<>(feedbackPage.getCurrent(), feedbackPage.getSize(), feedbackPage.getTotal());
        voPage.setRecords(BeanConvertUtil.convertList(feedbackPage.getRecords(), BizFeedbackVO.class));
        return voPage;
    }

    @Override
    public BizFeedbackVO getFeedbackVOById(Long id) {
        return BeanConvertUtil.convert(getById(id), BizFeedbackVO.class);
    }

    @Override
    public long getPendingCount() {
        Long count = baseMapper.selectCount(new LambdaQueryWrapper<BizFeedback>()
                .eq(BizFeedback::getStatus, STATUS_PENDING));
        return count == null ? 0L : count;
    }

}
