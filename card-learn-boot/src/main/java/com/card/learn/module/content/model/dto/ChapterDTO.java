package com.card.learn.module.content.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 章节新增/编辑DTO
 */
@Data
public class ChapterDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long chapterId;

    @NotNull(message = "科目ID不能为空")
    private Long subjectId;

    /** 父章节ID，顶级章传 0 或不传 */
    private Long parentId = 0L;

    @NotBlank(message = "章节名称不能为空")
    private String chapterName;

    private Integer orderNum = 0;

    private String description;
}
