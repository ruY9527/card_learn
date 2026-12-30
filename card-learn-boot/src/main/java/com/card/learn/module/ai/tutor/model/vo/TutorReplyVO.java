package com.card.learn.module.ai.tutor.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 私教追问响应（v3.0）：含本轮用户/AI 消息、降级提示与剩余配额
 */
@Data
public class TutorReplyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sessionId;

    private TutorMessageVO userMessage;

    private TutorMessageVO assistantMessage;

    /** AI 未配置/配额耗尽/超时时为 true，assistantMessage 为明确提示 */
    private Boolean degraded;

    /** 降级原因（degraded=true 时非空） */
    private String degradeReason;

    /** 今日剩余 AI 配额，-1 表示不限次 */
    private Integer remainingToday;

    /** 当前会话累计消息数 */
    private Integer messageCount;

    /** v7.0 实际命中的模型档案ID */
    private Long profileId;

    /** v7.0 实际响应模型名称 */
    private String modelName;

    /** v7.0 是否触发了主备自动故障转移 */
    private Boolean fallbackUsed;

    /** v7.0 当前会话的 L2 滚动压缩摘要（如有更新同步回传） */
    private String summaryText;
}
