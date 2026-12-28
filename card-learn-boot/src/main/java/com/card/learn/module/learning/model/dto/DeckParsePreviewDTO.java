package com.card.learn.module.learning.model.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 个人卡组文本导入预演请求 DTO（v5.0）
 */
@Data
@ApiModel("卡组文本导入预演请求")
public class DeckParsePreviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("待解析的卡片文本（支持 JSON / Markdown / Anki TSV）")
    private String content;

    @ApiModelProperty("可选文件名提示（如 cards.md / cards.json / cards.tsv）")
    private String fileName;

    @ApiModelProperty("可选格式：AUTO / JSON / MARKDOWN / ANKI_TSV")
    private String format;
}
