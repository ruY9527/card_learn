package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 科目正确率诊断
 */
@Data
public class SubjectAccuracyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private String subjectName;
    private int total;
    private int correct;
    private double accuracy;
}
