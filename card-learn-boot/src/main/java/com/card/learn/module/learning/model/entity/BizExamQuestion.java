package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 真题与模拟试卷题目表实体（v2.0）
 */
@Data
@TableName("biz_exam_question")
public class BizExamQuestion implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "question_id", type = IdType.AUTO)
    private Long questionId;

    private Long paperId;
    private Long subjectId;
    private Long chapterId;
    private Long relatedCardId;
    private Integer questionNo;
    private String questionType;
    private String stem;
    private String optionsJson;
    private String answer;
    private String analysis;
    private BigDecimal score;
    private Integer difficultyLevel;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
