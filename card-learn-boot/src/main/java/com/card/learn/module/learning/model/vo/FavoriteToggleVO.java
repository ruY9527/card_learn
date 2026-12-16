package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 收藏切换结果
 */
@Data
public class FavoriteToggleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean favorited;

    private int totalCount;
}
