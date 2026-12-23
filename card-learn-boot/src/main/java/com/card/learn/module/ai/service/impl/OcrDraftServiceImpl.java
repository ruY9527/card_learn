package com.card.learn.module.ai.service.impl;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.model.dto.AiConvertV2DTO;
import com.card.learn.module.ai.model.dto.OcrDraftDTO;
import com.card.learn.module.ai.model.vo.OcrDraftVO;
import com.card.learn.module.ai.service.AiCardService;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.IOcrDraftService;
import com.card.learn.module.ai.support.AiPromptTemplates;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Base64;
import java.util.List;

/**
 * 拍题/文本快速制卡桥接实现（v2.8）
 * <p>图片 Base64 解码后 ≤ 4MB；配置了多模态模型时提取文字，否则返回清晰提示并支持粘贴文本透传 convertV2。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OcrDraftServiceImpl implements IOcrDraftService {

    public static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;
    private static final int DEFAULT_MAX_CARDS = 10;
    private static final int MAX_CARDS_LIMIT = 30;
    private static final String MODE_RULE = "RULE";
    private static final String BASE64_PREFIX = "base64,";

    private final AiConfigService aiConfigService;
    private final AiCardService aiCardService;
    private final OpenAiCompatibleClient llmClient;

    @Override
    public OcrDraftVO extractToDrafts(OcrDraftDTO dto) {
        if (dto == null || dto.getSubjectId() == null) {
            throw new BusinessException("请选择目标科目");
        }
        String image = normalizeBase64(dto.getImageBase64());
        String rawText = dto.getRawText() == null ? "" : dto.getRawText().trim();
        LlmRuntimeConfig config = aiConfigService.getRuntimeConfig();
        OcrDraftVO vo = new OcrDraftVO();
        String text;

        if (!image.isEmpty()) {
            byte[] decoded = decodeAndCheck(image);
            if (config != null && config.isConfigured()) {
                text = llmClient.chatContent(config, LlmChatRequest.of(
                        config.getModel(),
                        AiPromptTemplates.OCR_EXTRACT_SYSTEM_PROMPT,
                        AiPromptTemplates.ocrExtractUserPrompt(image),
                        config.getMaxTokens() > 0 ? config.getMaxTokens() : 2048));
                vo.setNotice("已完成图片文字识别，请核对后保存草稿");
            } else if (!rawText.isEmpty()) {
                text = rawText;
                vo.setNotice("未配置多模态模型，已使用粘贴文本继续制卡");
            } else {
                vo.setNeedsText(true);
                vo.setNotice("未配置多模态视觉模型，请粘贴题目文本后继续制卡（图片不超过 4MB）");
                return vo;
            }
        } else {
            text = rawText;
        }
        if (text == null || text.trim().isEmpty()) {
            throw new BusinessException("请上传图片或粘贴题目文本");
        }

        AiConvertV2DTO convertDto = new AiConvertV2DTO();
        convertDto.setSubjectId(dto.getSubjectId());
        convertDto.setContent(text);
        int maxCards = dto.getMaxCards() == null ? DEFAULT_MAX_CARDS : dto.getMaxCards();
        convertDto.setMaxCards(Math.max(1, Math.min(MAX_CARDS_LIMIT, maxCards)));
        String mode = dto.getMode() == null || dto.getMode().trim().isEmpty()
                ? (config != null && config.isConfigured() ? "LLM" : MODE_RULE)
                : dto.getMode().trim().toUpperCase();
        convertDto.setMode(mode);

        List<AiCardDTO> drafts = aiCardService.convertTextV2(convertDto);
        vo.setDrafts(drafts == null ? new java.util.ArrayList<AiCardDTO>() : drafts);
        vo.setExtractedText(text);
        vo.setMode(mode);
        return vo;
    }

    private String normalizeBase64(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        int idx = value.indexOf(BASE64_PREFIX);
        if (idx >= 0) {
            value = value.substring(idx + BASE64_PREFIX.length());
        }
        return value.trim();
    }

    private byte[] decodeAndCheck(String base64) {
        if (base64.length() > (long) MAX_IMAGE_BYTES * 4 / 3 + 8) {
            throw new BusinessException("图片超过 4MB 上限");
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(base64);
            if (bytes.length > MAX_IMAGE_BYTES) {
                throw new BusinessException("图片超过 4MB 上限");
            }
            return bytes;
        } catch (IllegalArgumentException e) {
            throw new BusinessException("图片 Base64 格式非法");
        }
    }
}
