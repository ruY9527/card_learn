package com.card.learn.module.learning.model.dto;

import lombok.Data;

/**
 * 一键顺延分散请求 DTO
 */
@Data
public class SmartReviewRebalanceDTO {

    /** 分散天数（3-7 天，默认 5 天） */
    private Integer spreadDays;
}
