package com.card.learn.module.ai.service;

import com.card.learn.module.ai.model.dto.OcrDraftDTO;
import com.card.learn.module.ai.model.vo.OcrDraftVO;

/**
 * 拍题/文本快速制卡桥接服务（v2.8）
 */
public interface IOcrDraftService {

    /** 图片 Base64 提取文字或原始文本透传至 AiCardService.convertV2 生成草稿预览 */
    OcrDraftVO extractToDrafts(OcrDraftDTO dto);
}
