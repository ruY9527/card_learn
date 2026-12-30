package com.card.learn.module.ai.discussion.model.vo;

import com.card.learn.module.ai.discussion.model.dto.DiscussionParticipantDTO;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 多 AI 圆桌会话摘要视图
 */
@Data
public class DiscussionSessionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long discussionId;
    private String sessionType;
    private String scriptCode;
    private String title;
    private String topic;
    private Long cardId;
    private Long subjectId;
    private List<DiscussionParticipantDTO> participants = new ArrayList<DiscussionParticipantDTO>();
    private Integer maxRounds;
    private Integer currentRound;
    private Integer nextSpeakerIndex;
    private String status;
    private String summaryText;
    private Integer totalTokens;
    private LocalDateTime lastActiveAt;
    private LocalDateTime createTime;
}
