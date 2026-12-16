package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 单卡收藏状态（刷卡页轻量查询）
 */
@Data
public class FavoriteCheckVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    private boolean favorited;
}
