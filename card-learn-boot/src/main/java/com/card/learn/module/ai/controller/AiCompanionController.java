package com.card.learn.module.ai.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.ai.model.dto.AiCompareDTO;
import com.card.learn.module.ai.model.dto.AiExplainDTO;
import com.card.learn.module.ai.model.dto.AiFeynmanDTO;
import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.ai.model.vo.AiQuotaVO;
import com.card.learn.module.ai.model.vo.FeynmanRecordVO;
import com.card.learn.module.ai.service.AiCompanionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * AI 伴学助教控制器（全部需要登录态，用户身份从 SecurityContext 获取）
 */
@RestController
@RequestMapping("/ai/companion")
@Api(tags = "AI 伴学助教")
@RequiredArgsConstructor
public class AiCompanionController {

    private final AiCompanionService aiCompanionService;

    @PostMapping("/explain")
    @ApiOperation("深入讲解")
    public Result<AiCompanionVO> explain(@RequestBody @Valid AiExplainDTO dto) {
        return Result.success(aiCompanionService.explain(dto));
    }

    @PostMapping("/compare")
    @ApiOperation("易混对比")
    public Result<AiCompanionVO> compare(@RequestBody @Valid AiCompareDTO dto) {
        return Result.success(aiCompanionService.compare(dto));
    }

    @PostMapping("/feynman")
    @ApiOperation("费曼自测（AI 批改打分）")
    public Result<FeynmanRecordVO> feynman(@RequestBody @Valid AiFeynmanDTO dto) {
        return Result.success(aiCompanionService.feynman(dto));
    }

    @GetMapping("/feynman/history")
    @ApiOperation("历史费曼自测记录")
    public Result<List<FeynmanRecordVO>> feynmanHistory(@RequestParam Long cardId,
                                                         @RequestParam(required = false, defaultValue = "10") Integer limit) {
        return Result.success(aiCompanionService.feynmanHistory(cardId, limit));
    }

    @GetMapping("/quota")
    @ApiOperation("查询今日 AI 配额与开关状态")
    public Result<AiQuotaVO> quota() {
        return Result.success(aiCompanionService.quota());
    }
}
