package com.card.learn.module.community.controller;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.Result;
import com.card.learn.module.community.model.dto.FeedbackQueryDTO;
import com.card.learn.module.community.model.entity.BizFeedback;
import com.card.learn.module.community.service.IBizFeedbackService;
import com.card.learn.module.community.model.vo.FeedbackVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.*;
import com.card.learn.module.community.model.vo.BizFeedbackVO;

/**
 * 管理端反馈控制器
 */
@RestController
@RequestMapping("/feedback")
@Api(tags = "反馈管理")
@RequiredArgsConstructor
public class AdminFeedbackController {

    private final IBizFeedbackService feedbackService;

    /**
     * 分页查询反馈列表
     */
    @GetMapping("/page")
    @ApiOperation("分页查询反馈")
    public Result<Page<FeedbackVO>> page(FeedbackQueryDTO queryDTO) {
        return Result.success(feedbackService.pageFeedback(queryDTO));
    }

    /**
     * 获取反馈详情
     */
    @GetMapping("/{id}")
    @ApiOperation("获取反馈详情")
    public Result<BizFeedbackVO> getById(@PathVariable Long id) {
        BizFeedbackVO feedback = feedbackService.getFeedbackVOById(id);
        if (feedback == null) {
            return Result.error(AppMessages.FEEDBACK_NOT_FOUND);
        }
        return Result.success(feedback);
    }

    /**
     * 处理反馈（更新状态和回复）
     */
    @PutMapping("/{id}/process")
    @ApiOperation("处理反馈")
    public Result<Void> processFeedback(
            @PathVariable Long id,
            @RequestParam String status,
            @RequestParam(required = false) String adminReply) {
        feedbackService.processFeedback(id, status, adminReply);
        return Result.success();
    }

    /**
     * 删除反馈
     */
    @DeleteMapping("/{id}")
    @ApiOperation("删除反馈")
    public Result<Void> delete(@PathVariable Long id) {
        feedbackService.removeById(id);
        return Result.success();
    }

    /**
     * 获取待处理反馈数量
     */
    @GetMapping("/pending/count")
    @ApiOperation("获取待处理反馈数量")
    public Result<Long> getPendingCount() {
        long count = feedbackService.lambdaQuery()
                .eq(BizFeedback::getStatus, "0")
                .count();
        return Result.success(count);
    }

}