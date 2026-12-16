package com.card.learn.module.learning.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.QuizAnswerDTO;
import com.card.learn.module.learning.model.dto.QuizStartDTO;
import com.card.learn.module.learning.model.vo.QuizHistoryVO;
import com.card.learn.module.learning.model.vo.QuizReportVO;
import com.card.learn.module.learning.model.vo.QuizStartVO;
import com.card.learn.module.learning.service.IQuizService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考前冲刺模拟快测控制器
 */
@RestController
@RequestMapping("/learning/quiz")
@Api(tags = "考前冲刺模拟快测")
@RequiredArgsConstructor
public class QuizController {

    private final IQuizService quizService;

    private final SecurityUtils securityUtils;

    @PostMapping("/start")
    @ApiOperation("开考并组卷")
    public Result<QuizStartVO> start(@RequestBody @Validated QuizStartDTO dto) {
        return Result.success(quizService.start(securityUtils.getCurrentUserId(), dto));
    }

    @PostMapping("/{sessionId}/answer")
    @ApiOperation("单题自评")
    public Result<Void> answer(@PathVariable Long sessionId,
                               @RequestBody @Validated QuizAnswerDTO dto) {
        quizService.answer(securityUtils.getCurrentUserId(), sessionId, dto);
        return Result.success();
    }

    @PostMapping("/{sessionId}/finish")
    @ApiOperation("交卷并生成诊断报告")
    public Result<QuizReportVO> finish(@PathVariable Long sessionId,
                                       @RequestParam(defaultValue = "false") Boolean syncToSm2) {
        return Result.success(quizService.finish(securityUtils.getCurrentUserId(), sessionId,
                Boolean.TRUE.equals(syncToSm2)));
    }

    @GetMapping("/history")
    @ApiOperation("历史快测记录与分数趋势")
    public Result<Page<QuizHistoryVO>> history(@RequestParam(defaultValue = "1") Integer pageNum,
                                               @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(quizService.history(securityUtils.getCurrentUserId(), pageNum, pageSize));
    }

    @GetMapping("/{sessionId}/report")
    @ApiOperation("复盘诊断报告")
    public Result<QuizReportVO> report(@PathVariable Long sessionId) {
        return Result.success(quizService.report(securityUtils.getCurrentUserId(), sessionId));
    }
}
