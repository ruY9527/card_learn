package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.exam.ExamEssayGrader;
import com.card.learn.module.learning.model.dto.ExamSaveAnswerDTO;
import com.card.learn.module.learning.model.dto.ExamStartDTO;
import com.card.learn.module.learning.model.dto.ExamToCardsDTO;
import com.card.learn.module.learning.model.vo.ExamAttemptSummaryVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamReportVO;
import com.card.learn.module.learning.model.vo.ExamStartVO;
import com.card.learn.module.learning.service.IExamService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 学习端真题模考控制器（v2.0，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/exam")
@Api(tags = "真题模考")
@RequiredArgsConstructor
public class ExamController {

    private final IExamService examService;
    private final ExamEssayGrader examEssayGrader;
    private final SecurityUtils securityUtils;

    @GetMapping("/papers")
    @ApiOperation("获取已发布试卷列表及个人成绩")
    public Result<List<ExamPaperVO>> listPapers(
            @RequestParam(value = "subjectId", required = false) Long subjectId) {
        return Result.success(examService.listPublishedPapers(securityUtils.getCurrentUserId(), subjectId));
    }

    @GetMapping("/attempts/in-progress")
    @ApiOperation("查询本人未交卷的模考会话摘要列表")
    public Result<List<ExamAttemptSummaryVO>> listInProgressAttempts() {
        return Result.success(examService.listInProgress(securityUtils.getCurrentUserId()));
    }

    @PostMapping("/attempts/start")
    @ApiOperation("开始一场限时模考")
    public Result<ExamStartVO> startAttempt(@RequestBody ExamStartDTO dto) {
        Long paperId = dto == null ? null : dto.getPaperId();
        return Result.success(examService.startAttempt(securityUtils.getCurrentUserId(), paperId));
    }

    @GetMapping("/attempts/{attemptId}")
    @ApiOperation("恢复本人进行中的模考会话（剥离答案解析并回显暂存答案与剩余秒数）")
    public Result<ExamStartVO> resumeAttempt(@PathVariable Long attemptId) {
        return Result.success(examService.resumeAttempt(securityUtils.getCurrentUserId(), attemptId));
    }

    @DeleteMapping("/attempts/{attemptId}")
    @ApiOperation("放弃并删除本人进行中的模考会话及暂存答案（已交卷拒绝删除）")
    public Result<Void> discardAttempt(@PathVariable Long attemptId) {
        examService.discardAttempt(securityUtils.getCurrentUserId(), attemptId);
        return Result.success();
    }

    @PostMapping("/attempts/{attemptId}/save")
    @ApiOperation("暂存单题答案")
    public Result<Void> saveAnswer(
            @PathVariable Long attemptId,
            @RequestBody ExamSaveAnswerDTO dto) {
        examService.saveAnswer(securityUtils.getCurrentUserId(), attemptId, dto);
        return Result.success();
    }

    @PostMapping("/attempts/{attemptId}/submit")
    @ApiOperation("交卷自动判分并生成诊断报告")
    public Result<ExamReportVO> submitAttempt(@PathVariable Long attemptId) {
        return Result.success(examService.submitAttempt(securityUtils.getCurrentUserId(), attemptId));
    }

    @PostMapping("/attempts/{attemptId}/to-cards")
    @ApiOperation("将模考错题转存闪卡草稿或回流复习调度")
    public Result<Map<String, Object>> convertWrongToCards(
            @PathVariable Long attemptId,
            @RequestBody(required = false) ExamToCardsDTO dto) {
        return Result.success(examService.convertWrongToCards(securityUtils.getCurrentUserId(), attemptId, dto));
    }

    @PostMapping("/attempts/{attemptId}/grade-essay")
    @ApiOperation("自动批改模考简答题并重算总分")
    public Result<Map<String, Object>> gradeEssays(@PathVariable Long attemptId) {
        return Result.success(examEssayGrader.gradeAttemptEssays(securityUtils.getCurrentUserId(), attemptId));
    }

    @GetMapping("/history")
    @ApiOperation("查询个人模考历史记录")
    public Result<List<ExamAttemptSummaryVO>> listHistory() {
        return Result.success(examService.listHistory(securityUtils.getCurrentUserId()));
    }
}
