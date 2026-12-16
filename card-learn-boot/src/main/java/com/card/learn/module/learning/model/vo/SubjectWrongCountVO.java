package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 错题按科目分布
 */
@Data
public class SubjectWrongCountVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private String subjectName;
    private int count;
}
