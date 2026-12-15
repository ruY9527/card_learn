package com.card.learn.module.ai.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 费曼自测请求 DTO
 */
@Data
public class AiFeynmanDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卡片ID不能为空")
    private Long cardId;

    @NotBlank(message = "请输入你的复述内容")
    @Size(min = 10, max = 1000, message = "复述内容长度需在 10-1000 字之间")
    private String userAnswer;
}
