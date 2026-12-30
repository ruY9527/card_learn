package com.card.learn.module.ai.tutor.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 创建私教会话请求（v3.0）
 */
@Data
public class TutorSessionCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 绑定的知识点卡片ID（可选） */
    private Long cardId;

    /** 所属科目ID（可选） */
    private Long subjectId;

    /** 会话标题（可选，缺省自动生成） */
    private String title;

    /** 教学模式：SOCRATIC / QA / EXAMPLE */
    private String mode;

    /** v7.0 可选绑定的模型档案ID */
    private Long profileId;
}
