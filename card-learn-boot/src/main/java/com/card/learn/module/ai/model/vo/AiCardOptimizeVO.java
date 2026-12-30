package com.card.learn.module.ai.model.vo;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 结合扩展资料优化卡片响应 VO（v6.7）
 */
@Data
public class AiCardOptimizeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    private String originalFrontContent;

    private String originalBackContent;

    private String optimizedFrontContent;

    private String optimizedBackContent;

    /** 本次优化要点说明列表 */
    private List<String> optimizationNotes = new ArrayList<String>();

    /** 推荐补充/调整的标签 */
    private List<String> suggestedTags = new ArrayList<String>();

    /** 建议拆分的关联子卡片 */
    private List<AiCardDTO> suggestedSubCards = new ArrayList<AiCardDTO>();

    /** 本次参与优化的扩展资料摘要清单 */
    private List<CardResourceDTO> usedResources = new ArrayList<CardResourceDTO>();

    private String modelName;

    private Boolean degraded;

    private String degradeReason;
}
