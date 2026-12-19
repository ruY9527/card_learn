package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * AI 伴学讲解/对比结果 VO（explain 与 compare 共用）
 */
@Data
public class AiCompanionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    /** EXPLAIN / COMPARE */
    private String actionType;

    /** AI 生成的 Markdown 内容 */
    private String resultMarkdown;

    /** 生成使用的模型 */
    private String modelName;

    /** 是否命中缓存 */
    private Boolean cacheHit;

    /** 卡片内容摘要（用于缓存失效校验） */
    private String contentHash;

    /** 关联卡片ID列表（COMPARE 使用） */
    private List<Long> relatedCardIds;

    /** RAG 召回的引用来源列表（v2.0） */
    private List<RagSourceVO> ragSources;

    @Data
    public static class RagSourceVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long cardId;
        private String frontTitle;
        private String relationType;
    }
}
