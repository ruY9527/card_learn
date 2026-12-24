package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.vo.WeakTagVO;
import com.card.learn.module.learning.stats.WeakTagSupport;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 跨章节薄弱标签诊断控制器（v3.4，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/stats")
@Api(tags = "薄弱标签诊断")
@RequiredArgsConstructor
public class WeakTagController {

    private final WeakTagSupport weakTagSupport;
    private final SecurityUtils securityUtils;

    @GetMapping("/weak-tags")
    @ApiOperation("获取当前登录用户跨章节薄弱标签榜（按薄弱程度降序）")
    public Result<List<WeakTagVO>> weakTags(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "limit", defaultValue = "20") int limit) {
        return Result.success(weakTagSupport.weakTags(securityUtils.getCurrentUserId(), subjectId, limit));
    }
}
