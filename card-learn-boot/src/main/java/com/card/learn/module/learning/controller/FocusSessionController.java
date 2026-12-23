package com.card.learn.module.learning.controller;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.FocusFinishDTO;
import com.card.learn.module.learning.model.dto.FocusStartDTO;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.vo.FocusSummaryVO;
import com.card.learn.module.learning.service.IFocusSessionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 专注番茄钟会话控制器（v2.9，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/focus")
@Api(tags = "专注番茄钟")
@RequiredArgsConstructor
public class FocusSessionController {

    private final SecurityUtils securityUtils;
    private final IFocusSessionService focusSessionService;

    @PostMapping("/start")
    @ApiOperation("开始一段专注会话（可绑定科目/章节/自习室）")
    public Result<BizFocusSession> start(@RequestBody(required = false) FocusStartDTO dto) {
        return Result.success(focusSessionService.start(requireUserId(), dto));
    }

    @PostMapping("/{sessionId}/finish")
    @ApiOperation("结束专注会话，实际时长≥10分钟且每日≤4次时幂等奖励经验")
    public Result<Map<String, Object>> finish(@PathVariable Long sessionId,
                                              @RequestBody(required = false) FocusFinishDTO dto) {
        return Result.success(focusSessionService.finish(requireUserId(), sessionId, dto));
    }

    @GetMapping("/summary")
    @ApiOperation("查询个人专注统计概览")
    public Result<FocusSummaryVO> summary() {
        return Result.success(focusSessionService.summary(requireUserId()));
    }

    private Long requireUserId() {
        Long userId = securityUtils.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        return userId;
    }
}
