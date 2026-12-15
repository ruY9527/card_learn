package com.card.learn.module.ai.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 两阶段智能抽卡请求 DTO（/ai/convert/v2）
 */
@Data
public class AiConvertV2DTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 目标科目ID */
    @NotNull(message = "请选择目标科目")
    private Long subjectId;

    /** 原文内容（上限 20000 字） */
    @NotBlank(message = "请输入需要转换的知识内容")
    @Size(max = 20000, message = "知识内容长度不能超过 20000 字")
    private String content;

    /** 生成张数上限（默认 15，最大 30） */
    private Integer maxCards;

    /** 转换模式：LLM（默认）/ RULE */
    private String mode;
}
