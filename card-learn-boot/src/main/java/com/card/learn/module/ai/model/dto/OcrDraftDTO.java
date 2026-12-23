package com.card.learn.module.ai.model.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 拍题/截图快速制卡请求 DTO（/ai/ocr/extract-to-drafts）
 */
@Data
public class OcrDraftDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 目标科目ID */
    @NotNull(message = "请选择目标科目")
    private Long subjectId;

    /** 图片 Base64（可带 data:image/...;base64, 前缀，解码后 ≤ 4MB） */
    private String imageBase64;

    /** 已识别或用户粘贴的原始文本 */
    private String rawText;

    /** 生成张数上限（默认 10，最大 30） */
    private Integer maxCards;

    /** 制卡模式：LLM / RULE（默认跟随 AI 配置） */
    private String mode;
}
