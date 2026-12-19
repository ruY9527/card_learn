package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 模考错题转存闪卡并回流调度 DTO（v2.0）
 */
@Data
public class ExamToCardsDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<Long> questionIds = new ArrayList<Long>();
    private Boolean syncToScheduler = Boolean.TRUE;
}
