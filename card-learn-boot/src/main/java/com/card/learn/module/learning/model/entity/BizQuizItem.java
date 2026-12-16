package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 模拟快测题目明细（v1.6）
 */
@Data
@TableName("biz_quiz_item")
public class BizQuizItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long cardId;

    private Integer seqNo;

    /** 自评结果：0不会 1模糊 2掌握 */
    private Integer resultStatus;

    private Integer timeSpentSec;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime answeredTime;
}
