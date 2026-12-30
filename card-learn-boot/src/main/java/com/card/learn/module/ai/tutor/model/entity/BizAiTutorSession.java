package com.card.learn.module.ai.tutor.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 多轮苏格拉底私教会话实体（v3.0）
 */
@Data
@TableName("biz_ai_tutor_session")
public class BizAiTutorSession implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "session_id", type = IdType.AUTO)
    private Long sessionId;

    private Long userId;

    private Long cardId;

    private Long subjectId;

    private String title;

    private String mode;

    /** v7.0 会话绑定的模型档案ID */
    private Long profileId;

    /** v7.0 L2 滚动压缩摘要 */
    private String summaryText;

    /** v7.0 已摘要到的消息ID水位线 */
    private Long summaryUntilMsgId;

    /** v7.0 会话级上下文偏好 JSON */
    private String contextConfigJson;

    private Integer messageCount;

    private LocalDateTime lastActiveAt;

    private LocalDateTime createTime;
}
