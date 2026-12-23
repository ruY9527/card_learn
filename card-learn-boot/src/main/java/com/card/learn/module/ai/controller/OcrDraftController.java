package com.card.learn.module.ai.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.ai.model.dto.OcrDraftDTO;
import com.card.learn.module.ai.model.vo.OcrDraftVO;
import com.card.learn.module.ai.service.IOcrDraftService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 多模态拍题/文本快速制卡桥接控制器（v2.8，登录态鉴权）
 */
@RestController
@RequestMapping("/ai/ocr")
@Api(tags = "拍题快速制卡")
@RequiredArgsConstructor
public class OcrDraftController {

    private final IOcrDraftService ocrDraftService;

    @PostMapping("/extract-to-drafts")
    @ApiOperation("图片 Base64(≤4MB) 或原始文本提取并透传 convertV2 生成可编辑闪卡草稿")
    public Result<OcrDraftVO> extractToDrafts(@RequestBody @Valid OcrDraftDTO dto) {
        return Result.success(ocrDraftService.extractToDrafts(dto));
    }
}
