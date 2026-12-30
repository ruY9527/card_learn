package com.card.learn.module.question.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 题目与知识卡关联视图对象（双向展示，v7.2）
 */
@Data
public class QuestionCardLinkVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long relId;

    private Long questionId;

    /** 用于关联审核队列展示题干摘要 */
    private String questionStem;

    private Long cardId;

    private String cardFront;

    private String cardBack;

    private String cardType;

    private Long subjectId;

    private String subjectName;

    private Integer cardDifficulty;

    /** PRIMARY/SECONDARY/PREREQUISITE/DISTRACTOR */
    private String relationRole;

    private String optionKey;

    private BigDecimal weight;

    private String relationNote;

    /** MANUAL/AI_MATCH/WRONG_TO_CARD/IMPORT */
    private String linkSource;

    /** APPROVED/PENDING/REJECTED */
    private String auditStatus;

    private Integer sortOrder;

    /** 当前用户对该卡片的掌握状态：0未学 1模糊 2掌握（未登录或未学为 null/0） */
    private Integer userMasteryStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
