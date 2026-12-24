package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.vo.SmartFilterCardVO;
import com.card.learn.module.learning.smartfilter.SmartFilterCardSupport;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 多维动态筛卡控制器（v3.3，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/cards")
@Api(tags = "多维动态筛卡")
@RequiredArgsConstructor
public class SmartFilterCardController {

    private final SmartFilterCardSupport smartFilterCardSupport;
    private final SecurityUtils securityUtils;

    @GetMapping("/smart-filter")
    @ApiOperation("按科目/章节/难度/题型/状态安全组合筛选知识卡片")
    public Result<List<SmartFilterCardVO>> smartFilter(
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) Integer minDifficulty,
            @RequestParam(required = false) String cardType,
            @RequestParam(required = false) String statusFilter,
            @RequestParam(required = false) Integer limit) {
        return Result.success(smartFilterCardSupport.smartFilter(
                securityUtils.getCurrentUserId(), subjectId, chapterId,
                minDifficulty, cardType, statusFilter, limit));
    }
}
