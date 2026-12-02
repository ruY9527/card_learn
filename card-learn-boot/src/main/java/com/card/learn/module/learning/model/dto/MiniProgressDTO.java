package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 小程序进度DTO
 */
@Data
public class MiniProgressDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long userId;
    private Integer status;  // 0未学, 1模糊, 2掌握
    private String source;   // 学习来源: web/ios/mini

}