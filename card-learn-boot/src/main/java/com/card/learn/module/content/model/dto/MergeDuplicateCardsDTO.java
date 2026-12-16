package com.card.learn.module.content.model.dto;

import lombok.Data;

import java.util.List;

/**
 * 合并重复卡片 DTO（v1.7）
 */
@Data
public class MergeDuplicateCardsDTO {

    /** 保留的主卡片ID */
    private Long keepCardId;

    /** 被合并并逻辑删除的冗余卡片ID列表 */
    private List<Long> removeCardIds;
}
