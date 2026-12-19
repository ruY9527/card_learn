package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 知识图谱子图 VO（v2.0）
 */
@Data
public class KnowledgeGraphVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long centerCardId;
    private Long subjectId;
    private List<GraphNodeVO> nodes = new ArrayList<GraphNodeVO>();
    private List<GraphEdgeVO> edges = new ArrayList<GraphEdgeVO>();

    @Data
    public static class GraphNodeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long cardId;
        private Long subjectId;
        private Long chapterId;
        private String title;
        private Integer difficultyLevel;
        /** 用户掌握状态: -1未学 0不熟 1模糊 2掌握 */
        private Integer masteryStatus;
        private int depth;
    }

    @Data
    public static class GraphEdgeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long edgeId;
        private Long sourceCardId;
        private Long targetCardId;
        private String edgeType;
        private BigDecimal weight;
        private String reason;
        private String sourceType;
    }
}
