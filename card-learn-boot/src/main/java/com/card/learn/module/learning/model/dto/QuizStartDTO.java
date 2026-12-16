package com.card.learn.module.learning.model.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 快测组卷请求
 */
@Data
public class QuizStartDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** WEAK_FIRST / CHAPTER / DECK / RANDOM */
    @NotBlank(message = "请选择组卷模式")
    private String mode;

    private Long subjectId;

    private Long chapterId;

    /** deckId = -1 约定为收藏夹 */
    private Long deckId;

    @NotNull(message = "请选择题数")
    @Min(value = 1, message = "题数至少为1")
    @Max(value = 30, message = "题数最多为30")
    private Integer count = 10;

    private Integer timeLimitSec;
}
