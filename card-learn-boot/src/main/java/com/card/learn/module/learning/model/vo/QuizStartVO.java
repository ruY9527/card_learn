package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 开考响应
 */
@Data
public class QuizStartVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sessionId;
    private String mode;
    private Integer totalCount;
    private Integer timeLimitSec;
    private List<QuizItemVO> items = new ArrayList<QuizItemVO>();
}
