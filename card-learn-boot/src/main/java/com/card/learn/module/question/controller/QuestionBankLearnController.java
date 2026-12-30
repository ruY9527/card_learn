package com.card.learn.module.question.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.question.model.dto.QuestionAttemptDTO;
import com.card.learn.module.question.model.dto.QuestionQueryDTO;
import com.card.learn.module.question.model.dto.QuestionStatUpdateDTO;
import com.card.learn.module.question.model.vo.CardQuestionSummaryVO;
import com.card.learn.module.question.model.vo.QuestionAttemptResultVO;
import com.card.learn.module.question.model.vo.QuestionBankStatsVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionSourceVO;
import com.card.learn.module.question.model.vo.QuestionUserStatVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import com.card.learn.module.question.service.IQuestionBankService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 学习端独立刷题与双向题卡联动控制器（v7.2）
 */
@RestController
@RequestMapping("/learning/questions")
@Api(tags = "学习端统一题库与双向刷题")
@RequiredArgsConstructor
public class QuestionBankLearnController {

    private final IQuestionBankService questionBankService;
    private final SecurityUtils securityUtils;

    @GetMapping("/stats")
    @ApiOperation("获取学习端题库与个人刷题统计")
    public Result<QuestionBankStatsVO> getStats() {
        return Result.success(questionBankService.getBankStats(securityUtils.getCurrentUserId()));
    }

    @GetMapping("/sources")
    @ApiOperation("获取可用题源筛选列表")
    public Result<List<QuestionSourceVO>> listSources(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "sourceType", required = false) String sourceType) {
        return Result.success(questionBankService.listSources(subjectId, sourceType, null, true));
    }

    @GetMapping("/drill")
    @ApiOperation("多维筛选分页刷题（按科目/题源类型/题源/年份/题型/未做·错题·收藏）")
    public Result<Page<QuestionVO>> drillQuestions(QuestionQueryDTO query) {
        return Result.success(questionBankService.pageLearnerQuestions(query, securityUtils.getCurrentUserId()));
    }

    @GetMapping("/by-card/{cardId}")
    @ApiOperation("正向联动：查询某张知识卡关联的题目及真题考频摘要")
    public Result<CardQuestionSummaryVO> getQuestionsByCard(@PathVariable Long cardId) {
        return Result.success(questionBankService.getCardQuestions(cardId, securityUtils.getCurrentUserId()));
    }

    @GetMapping("/card-counts")
    @ApiOperation("批量查询卡片关联题目数（用于刷卡工具栏角标）")
    public Result<Map<Long, Integer>> countByCardIds(@RequestParam("cardIds") List<Long> cardIds) {
        return Result.success(questionBankService.countQuestionsByCardIds(cardIds));
    }

    @GetMapping("/{questionId}")
    @ApiOperation("查询题目完整详情")
    public Result<QuestionVO> getQuestionDetail(@PathVariable Long questionId) {
        return Result.success(questionBankService.getQuestionDetail(questionId, securityUtils.getCurrentUserId(), false));
    }

    @GetMapping("/{questionId}/cards")
    @ApiOperation("反向溯源：查询某道题目关联的知识卡片及当前用户掌握态")
    public Result<List<QuestionCardLinkVO>> getLinkedCards(@PathVariable Long questionId) {
        return Result.success(questionBankService.getQuestionLinkedCards(questionId, securityUtils.getCurrentUserId()));
    }

    @PostMapping("/{questionId}/attempt")
    @ApiOperation("提交单题作答（自动判分、更新错题统计、触发假会预警）")
    public Result<QuestionAttemptResultVO> submitAttempt(
            @PathVariable Long questionId,
            @RequestBody QuestionAttemptDTO dto) {
        return Result.success(questionBankService.submitAttempt(questionId, securityUtils.getCurrentUserId(), dto));
    }

    @PutMapping("/{questionId}/stat")
    @ApiOperation("更新单题收藏、解题心得或错因标签")
    public Result<QuestionUserStatVO> updateStat(
            @PathVariable Long questionId,
            @RequestBody QuestionStatUpdateDTO dto) {
        return Result.success(questionBankService.updateUserQuestionStat(questionId, securityUtils.getCurrentUserId(), dto));
    }
}
