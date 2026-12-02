package com.card.learn.module.ai.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.model.dto.AiConvertDTO;
import com.card.learn.module.ai.service.AiCardService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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

    @PostMapping("/convert")
    @ApiOperation("AI文本转卡片")
    public Result<List<AiCardDTO>> convert(@RequestBody AiConvertDTO dto) {
        return Result.success(aiCardService.convertText(dto.getContent()));
    }

    @PostMapping("/batchSave")
    @ApiOperation("批量保存AI生成的卡片")
    public Result<Void> batchSave(@RequestParam Long subjectId, @RequestBody List<AiCardDTO> cards) {
        aiCardService.batchSaveCards(subjectId, cards);
        return Result.success();
    }
}
