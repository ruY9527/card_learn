package com.card.learn.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.AppMessages;
import com.card.learn.common.Result;
import com.card.learn.dto.UserFeedbackQueryDTO;
import com.card.learn.entity.BizFeedback;
import com.card.learn.service.IBizFeedbackService;
import com.card.learn.util.SecurityUtils;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序端反馈控制器（需要登录）
 * 所有反馈查询/提交均从 SecurityContext 取当前登录用户，禁止信任前端传入的 userId（防 IDOR）。
 */
@RestController
@RequestMapping("/miniprogram/feedback")
@Api(tags = "小程序反馈接口（需登录）")
public class MiniFeedbackController {

    @Autowired
    private IBizFeedbackService feedbackService;

    @Autowired
    private SecurityUtils securityUtils;

    /**
     * 提交反馈
     */
    @PostMapping
    @ApiOperation("提交反馈")
    public Result<Void> submitFeedback(@RequestBody @Validated BizFeedback feedback) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_SUBMIT_FEEDBACK);
        }
        if (feedback.getType() == null || feedback.getType().isEmpty()) {
            return Result.error(AppMessages.FEEDBACK_TYPE_REQUIRED);
        }
        if (feedback.getContent() == null || feedback.getContent().isEmpty()) {
            return Result.error(AppMessages.FEEDBACK_CONTENT_REQUIRED);
        }
        feedback.setUserId(currentUserId);
        feedback.setStatus("0"); // 默认待处理
        feedbackService.save(feedback);
        return Result.success();
    }

    /**
     * 获取用户自己的反馈列表
     */
    @GetMapping("/list")
    @ApiOperation("获取用户反馈列表")
    public Result<Page<BizFeedback>> getUserFeedbackList(UserFeedbackQueryDTO queryDTO) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        queryDTO.setUserId(currentUserId);
        return Result.success(feedbackService.pageUserFeedback(queryDTO));
    }

    /**
     * 获取反馈详情（仅本人可见）
     */
    @GetMapping("/{id}")
    @ApiOperation("获取反馈详情")
    public Result<BizFeedback> getFeedbackDetail(@PathVariable Long id) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        BizFeedback feedback = feedbackService.getById(id);
        if (feedback == null || !currentUserId.equals(feedback.getUserId())) {
            // 不暴露他人反馈是否存在
            return Result.error(AppMessages.FEEDBACK_NOT_FOUND);
        }
        return Result.success(feedback);
    }

}
