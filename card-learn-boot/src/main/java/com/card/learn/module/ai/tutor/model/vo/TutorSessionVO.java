package com.card.learn.module.ai.tutor.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 私教会话视图（v3.0）
 */
@Data
public class TutorSessionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sessionId;

    private Long cardId;

    private Long subjectId;

    private String title;

    private String mode;

    /** v7.0 会话当前绑定的模型档案ID */
    private Long profileId;

    /** v7.0 L2 滚动压缩摘要 */
    private String summaryText;

    /** v7.0 已摘要到的消息ID水位线 */
    private Long summaryUntilMsgId;

    private Integer messageCount;

    private LocalDateTime lastActiveAt;

    private LocalDateTime createTime;
}
