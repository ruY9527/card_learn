package com.card.learn.module.content.model.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 批量归类卡片DTO
 */
@Data
public class ChapterAssignDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "章节ID不能为空")
    private Long chapterId;

    @NotEmpty(message = "请至少选择一张卡片")
    private List<Long> cardIds;
}
