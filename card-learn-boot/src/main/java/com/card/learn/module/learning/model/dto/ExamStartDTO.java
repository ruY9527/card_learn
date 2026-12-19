package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 开始模考 DTO（v2.0）
 */
@Data
public class ExamStartDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long paperId;
}
