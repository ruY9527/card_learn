package com.card.learn.module.ai.discussion.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * v7.0 双模型同题竞技场对比视图
 */
@Data
public class ArenaCompareVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String prompt;
    private SideResult left;
    private SideResult right;
    private Integer remainingToday;

    @Data
    public static class SideResult implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long profileId;
        private String profileName;
        private String modelName;
        private String content;
        private Integer totalTokens;
        private Long latencyMs;
        private Boolean fallbackUsed;
        private Boolean success;
        private String errorMsg;
    }
}
