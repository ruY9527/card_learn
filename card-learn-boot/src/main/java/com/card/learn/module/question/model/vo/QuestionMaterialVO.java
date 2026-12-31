package com.card.learn.module.question.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 共享材料/案例视图对象（v7.2）
 */
@Data
public class QuestionMaterialVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long materialId;

    private Long subjectId;

    private String subjectName;

    private Long sourceId;

    private String sourceName;

    private String title;

    private String materialType;

    private String materialContent;

    /** 关联本材料的子题数量 */
    private Integer questionCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
