package com.card.learn.module.learning.model.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 快测单题自评请求
 */
@Data
public class QuizAnswerDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "题号不能为空")
    @Min(value = 1, message = "题号从1开始")
    private Integer seqNo;

    /** 0不会 1模糊 2掌握 */
    @NotNull(message = "请提交自评结果")
    @Min(value = 0, message = "自评结果无效")
    @Max(value = 2, message = "自评结果无效")
    private Integer resultStatus;

    private Integer timeSpentSec = 0;
}
