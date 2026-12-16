package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 章节正确率诊断
 */
@Data
public class ChapterAccuracyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long chapterId;
    private String chapterName;
    private int total;
    private int correct;
    private double accuracy;
}
