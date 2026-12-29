package com.card.learn.module.content.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 学段元数据 VO（v6.0）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LearningStageVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String stageCode;
    private String stageName;
    private String subtitle;
    private Integer sortOrder;
}
