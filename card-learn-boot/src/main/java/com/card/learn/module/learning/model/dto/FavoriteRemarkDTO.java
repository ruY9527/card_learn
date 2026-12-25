package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 收藏备注更新请求（v3.8）
 */
@Data
public class FavoriteRemarkDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String remark;
}
