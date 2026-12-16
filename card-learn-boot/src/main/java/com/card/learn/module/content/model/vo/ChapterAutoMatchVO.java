package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 标签自动匹配建议
 */
@Data
public class ChapterAutoMatchVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private String frontContent;
    private Long suggestedChapterId;
    private String suggestedChapterName;
    private String matchedTagName;

    /** 本次请求是否直接落库 */
    private boolean applied;
}
