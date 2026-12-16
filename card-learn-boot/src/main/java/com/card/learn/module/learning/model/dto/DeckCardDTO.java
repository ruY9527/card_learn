package com.card.learn.module.learning.model.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 卡组批量加卡请求
 */
@Data
public class DeckCardDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卡组ID不能为空")
    private Long deckId;

    @NotEmpty(message = "请至少选择一张卡片")
    private List<Long> cardIds;
}
