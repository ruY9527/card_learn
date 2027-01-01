package com.card.learn.module.content.event;

/**
 * 知识卡片删除领域事件（用于解耦清理题库关联等跨模块依赖）
 */
public class CardDeletedEvent {

    private final Long cardId;

    public CardDeletedEvent(Long cardId) {
        this.cardId = cardId;
    }

    public Long getCardId() {
        return cardId;
    }
}
