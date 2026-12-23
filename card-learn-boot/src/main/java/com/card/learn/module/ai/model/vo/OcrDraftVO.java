package com.card.learn.module.ai.model.vo;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 拍题/文本快速制卡预览响应
 */
@Data
public class OcrDraftVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 可编辑闪卡草稿预览 */
    private List<AiCardDTO> drafts = new ArrayList<AiCardDTO>();

    /** 提取或透传的文本 */
    private String extractedText;

    /** 实际制卡模式：LLM / RULE */
    private String mode;

    /** 提示信息（如未配置多模态模型时引导粘贴文本） */
    private String notice;

    /** 是否需要用户手动粘贴文本 */
    private boolean needsText;
}
