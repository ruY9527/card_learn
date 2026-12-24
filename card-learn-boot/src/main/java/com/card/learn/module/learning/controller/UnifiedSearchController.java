package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.common.util.Preconditions;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.vo.UnifiedSearchVO;
import com.card.learn.module.learning.search.UnifiedSearchService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 全局统一搜索控制器（v3.5，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/search")
@Api(tags = "全局统一搜索")
@RequiredArgsConstructor
public class UnifiedSearchController {

    private final UnifiedSearchService unifiedSearchService;
    private final SecurityUtils securityUtils;

    @GetMapping
    @ApiOperation("跨模块统一检索已审核卡片、章节与已发布真题题干")
    public Result<UnifiedSearchVO> search(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "limit", defaultValue = "10") Integer limit) {
        Preconditions.requireUser(securityUtils.getCurrentUserId());
        return Result.success(unifiedSearchService.search(q, subjectId, limit));
    }
}
