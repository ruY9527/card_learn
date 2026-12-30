package com.card.learn.module.ai.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.model.dto.AiCardOptimizeDTO;
import com.card.learn.module.ai.model.dto.AiConvertDTO;
import com.card.learn.module.ai.model.dto.AiConvertV2DTO;
import com.card.learn.module.ai.model.dto.AiUrlConvertDTO;
import com.card.learn.module.ai.model.vo.AiCardOptimizeVO;
import com.card.learn.module.ai.model.vo.AiUrlConvertVO;
import com.card.learn.module.ai.model.vo.AiUsageStatsVO;
import com.card.learn.module.ai.service.AiCardOptimizeService;
import com.card.learn.module.ai.service.AiCardService;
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
 * AI智能工作站控制器
 */
@RestController
@RequestMapping("/ai")
@Api(tags = "AI智能工作站")
@RequiredArgsConstructor
public class AiController {

    private final AiCardService aiCardService;
    private final AiCardOptimizeService aiCardOptimizeService;

    @PostMapping("/convert")
    @ApiOperation("AI文本转卡片（规则解析，兼容旧接口）")
    public Result<List<AiCardDTO>> convert(@RequestBody AiConvertDTO dto) {
        return Result.success(aiCardService.convertText(dto.getContent()));
    }

    @PostMapping("/convert/v2")
    @ApiOperation("AI两阶段智能抽卡（考点提纲 + 结构化卡片 + 质量校验）")
    public Result<List<AiCardDTO>> convertV2(@RequestBody @Valid AiConvertV2DTO dto) {
        return Result.success(aiCardService.convertTextV2(dto));
    }

    @PostMapping("/convert/url")
    @ApiOperation("基于文章/视频 URL 智能抽卡（自动附带溯源扩展资料）")
    public Result<AiUrlConvertVO> convertFromUrl(@RequestBody @Valid AiUrlConvertDTO dto) {
        return Result.success(aiCardOptimizeService.convertFromUrl(dto));
    }

    @PostMapping("/optimize-card")
    @ApiOperation("结合文章/视频扩展资料 AI 一键优化卡片")
    public Result<AiCardOptimizeVO> optimizeCard(@RequestBody @Valid AiCardOptimizeDTO dto) {
        return Result.success(aiCardOptimizeService.optimizeCard(dto));
    }

    @PostMapping("/batchSave")
    @ApiOperation("批量保存AI生成的卡片")
    public Result<Void> batchSave(@RequestParam Long subjectId,
                                  @RequestParam(required = false) String saveTarget,
                                  @RequestBody List<AiCardDTO> cards) {
        aiCardService.batchSaveCards(subjectId, cards, saveTarget);
        return Result.success();
    }

    @GetMapping("/usage/stats")
    @ApiOperation("今日/近7日 AI Token 消耗概览")
    public Result<AiUsageStatsVO> usageStats() {
        return Result.success(aiCardService.getUsageStats());
    }
}
