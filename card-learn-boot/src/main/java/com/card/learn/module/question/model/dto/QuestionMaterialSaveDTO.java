package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 共享材料/临床病例新增/编辑 DTO（v7.2）
 */
@Data
public class QuestionMaterialSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;

    private Long sourceId;

    private String title;

    /** CLINICAL_CASE/CODE_SNIPPET/READING/SYSTEM_SCENARIO */
    private String materialType;

    private String materialContent;
}
