package com.card.learn.module.ai.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * v7.0 AI 高级策略配置（场景路由 + 三层上下文记忆 + 多AI圆桌剧本与熔断）
 */
@Data
public class AiAdvancedPolicyDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<SceneRouteItem> sceneRoutes = new ArrayList<SceneRouteItem>();
    private ContextPolicy contextPolicy = new ContextPolicy();
    private DiscussionPolicy discussionPolicy = new DiscussionPolicy();

    @Data
    public static class SceneRouteItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String scene;
        private String sceneLabel;
        private Long primaryProfileId;
        private Long fallbackProfileId;
        private Double temperature = 0.7;
        private Integer maxTokens = 2048;
    }

    @Data
    public static class ContextPolicy implements Serializable {
        private static final long serialVersionUID = 1L;
        /** L1 保留原文轮数 (4-20) */
        private int windowTurns = 10;
        /** 是否开启 L2 自动滚动摘要压缩 */
        private boolean autoSummaryEnabled = true;
        /** 超过多少轮自动触发摘要压缩 (4-20) */
        private int summaryTriggerTurns = 8;
        /** RAG 关联卡片召回条数 (0-8) */
        private int ragTopK = 3;
        /** 是否向系统提示注入学段与薄弱点学习者画像 */
        private boolean injectLearnerProfile = true;
        /** 是否默认启用 SSE 流式输出 */
        private boolean streamEnabled = true;
    }

    @Data
    public static class DiscussionScriptItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String code;
        private String name;
        private String description;
        private List<DiscussionRoleTemplate> roles = new ArrayList<DiscussionRoleTemplate>();
    }

    @Data
    public static class DiscussionRoleTemplate implements Serializable {
        private static final long serialVersionUID = 1L;
        private String name;
        private String roleKey;
        private String personaPrompt;
        private Long defaultProfileId;
    }

    @Data
    public static class DiscussionPolicy implements Serializable {
        private static final long serialVersionUID = 1L;
        /** 多 AI 自主圆桌与竞技场功能总开关 */
        private boolean enabled = true;
        /** 单次圆桌最大自主讨论轮数上限 (2-8) */
        private int maxRoundsLimit = 6;
        /** 默认轮数 (2-6) */
        private int defaultRounds = 3;
        /** 单会话累计 Token 熔断阈值 */
        private int maxSessionTokens = 24000;
        /** 每推进 1 位 AI 发言消耗的用户配额数 */
        private int quotaCostPerTurn = 1;
        /** 内置与自定义协作剧本 */
        private List<DiscussionScriptItem> scripts = new ArrayList<DiscussionScriptItem>();
    }
}
