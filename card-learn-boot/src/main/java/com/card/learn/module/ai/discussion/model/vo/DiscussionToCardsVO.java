package com.card.learn.module.ai.discussion.model.vo;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 从多 AI 圆桌提炼复习闪卡的结果视图
 */
@Data
public class DiscussionToCardsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long discussionId;
    private Long subjectId;
    private Boolean savedToDraft;
    private Integer cardCount;
    private List<AiCardDTO> cards = new ArrayList<AiCardDTO>();
}
