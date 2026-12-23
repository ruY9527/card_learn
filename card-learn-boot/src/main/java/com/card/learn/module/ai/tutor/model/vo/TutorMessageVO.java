package com.card.learn.module.ai.tutor.model.vo;

import com.card.learn.module.ai.model.vo.AiCompanionVO;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 私教消息视图（v3.0）
 */
@Data
public class TutorMessageVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long messageId;

    private Long sessionId;

    /** user / assistant */
    private String role;

    private String content;

    private List<AiCompanionVO.RagSourceVO> ragSources = new ArrayList<AiCompanionVO.RagSourceVO>();

    private String modelName;

    private Integer tokenUsed;

    private LocalDateTime createTime;
}
