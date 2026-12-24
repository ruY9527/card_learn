package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.briefing.DailyBriefingSupport;
import com.card.learn.module.learning.model.vo.DailyBriefingVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 每日备考晨报控制器（v3.3，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/briefing")
@Api(tags = "每日备考晨报")
@RequiredArgsConstructor
public class DailyBriefingController {

    private final DailyBriefingSupport dailyBriefingSupport;
    private final SecurityUtils securityUtils;

    @GetMapping("/today")
    @ApiOperation("获取当前登录用户今日备考晨报")
    public Result<DailyBriefingVO> today() {
        return Result.success(dailyBriefingSupport.buildTodayBriefing(securityUtils.getCurrentUserId()));
    }
}
