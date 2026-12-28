package com.card.learn.module.learning.model.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 个人卡组文本一键入库请求 DTO（v5.1）
 */
@Data
@ApiModel("卡组文本一键入库请求")
public class DeckImportTextDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("待解析并导入的卡片文本（支持 JSON / Markdown / Anki TSV）")
    private String content;

    @ApiModelProperty("可选文件名提示（如 cards.md / cards.json / cards.tsv）")
    private String fileName;

    @ApiModelProperty("可选格式：AUTO / JSON / MARKDOWN / ANKI_TSV")
    private String format;

    @ApiModelProperty("可选目标科目ID（缺省为 1）")
    private Long subjectId;

    @ApiModelProperty("是否跳过与卡组内已有卡片正面重复的条目（默认 true）")
    private Boolean skipDuplicates;
}
