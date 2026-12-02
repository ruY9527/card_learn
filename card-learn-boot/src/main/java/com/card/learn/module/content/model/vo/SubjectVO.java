package com.card.learn.module.content.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 科目视图对象（包含专业名称）
 */
@Data
public class SubjectVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;

    /** 所属专业ID */
    private Long majorId;

    /** 专业名称 */
    private String majorName;

    private String subjectName;

    private String icon;

    /** 排序 */
    private Integer orderNum;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

}
