package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户单题收藏/个人笔记/错因更新 DTO（v7.2）
 */
@Data
public class QuestionStatUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 1收藏 0取消收藏；为 null 时不修改 */
    private Integer favorited;

    /** 个人解题心得；为 null 时不修改 */
    private String personalNote;

    /** 错因标签；为 null 时不修改 */
    private String lastMistakeReason;
}
