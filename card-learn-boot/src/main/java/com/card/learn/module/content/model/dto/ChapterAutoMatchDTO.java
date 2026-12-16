package com.card.learn.module.content.model.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 标签自动匹配章节DTO
 */
@Data
public class ChapterAutoMatchDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "科目ID不能为空")
    private Long subjectId;

    /** true=仅预览建议；false=预览并落库 */
    private Boolean dryRun = Boolean.TRUE;
}
