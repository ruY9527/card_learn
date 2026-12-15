package com.card.learn.module.learning.controller;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.SmartReviewProfileUpdateDTO;
import com.card.learn.module.learning.model.dto.SmartReviewRebalanceDTO;
import com.card.learn.module.learning.model.vo.DailyLoadVO;
import com.card.learn.module.learning.model.vo.LearningProfileVO;
import com.card.learn.module.learning.model.vo.SmartReviewQueueVO;
import com.card.learn.module.learning.service.SmartReviewService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 智能复习 Controller（今日队列、一键顺延分散、学习画像与提醒偏好）
 */
@RestController
@RequestMapping("/learning/smart-review")
@Api(tags = "智能复习")
@RequiredArgsConstructor
public class SmartReviewController {

    private final SmartReviewService smartReviewService;

    private final SecurityUtils securityUtils;

    @GetMapping("/queue")
    @ApiOperation("获取今日智能复习队列")
    public Result<SmartReviewQueueVO> getQueue() {
        return Result.success(smartReviewService.getQueue(requireUserId()));
    }

    @PostMapping("/rebalance")
    @ApiOperation("一键顺延分散超载复习卡片")
    public Result<List<DailyLoadVO>> rebalance(@RequestBody(required = false) SmartReviewRebalanceDTO dto) {
        return Result.success(smartReviewService.rebalance(requireUserId(), dto));
    }

    @GetMapping("/profile")
    @ApiOperation("获取学习习惯画像与提醒偏好")
    public Result<LearningProfileVO> getProfile() {
        return Result.success(smartReviewService.getProfile(requireUserId()));
    }

    @PutMapping("/profile")
    @ApiOperation("更新学习习惯画像与提醒偏好")
    public Result<LearningProfileVO> updateProfile(@Validated @RequestBody SmartReviewProfileUpdateDTO dto) {
        return Result.success(smartReviewService.updateProfile(requireUserId(), dto));
    }

    private Long requireUserId() {
        Long userId = securityUtils.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException(AppMessages.PLEASE_LOGIN_FIRST);
        }
        return userId;
    }
}
