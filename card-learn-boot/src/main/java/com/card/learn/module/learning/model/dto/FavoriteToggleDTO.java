package com.card.learn.module.learning.model.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 收藏切换请求
 */
@Data
public class FavoriteToggleDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卡片ID不能为空")
    private Long cardId;

    private String remark;
}
