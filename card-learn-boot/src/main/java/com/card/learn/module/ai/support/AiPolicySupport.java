package com.card.learn.module.ai.support;

import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.system.model.entity.SysConfig;
import com.card.learn.module.system.service.ISysConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 多模型路由、上下文记忆与圆桌剧本策略管理支撑
 */
@Slf4j
public final class AiPolicySupport {

    private AiPolicySupport() {
    }

    public static AiAdvancedPolicyDTO loadPolicyFromDb(ISysConfigService sysConfigService, ObjectMapper objectMapper) {
        try {
            String raw = sysConfigService.getConfigValue(IAiModelGatewayService.POLICY_CONFIG_KEY);
            if (raw != null && !raw.trim().isEmpty()) {
                return normalizePolicy(objectMapper.readValue(raw, AiAdvancedPolicyDTO.class));
            }
        } catch (Exception e) {
            log.warn("加载 ai.v7_policy 失败，回退默认策略: {}", e.getMessage());
        }
        return buildDefaultPolicy();
    }

    public static void persistPolicy(ISysConfigService sysConfigService, ObjectMapper objectMapper, AiAdvancedPolicyDTO dto) {
        try {
            String json = objectMapper.writeValueAsString(dto);
            SysConfig existing = sysConfigService.getConfigByKey(IAiModelGatewayService.POLICY_CONFIG_KEY);
            if (existing == null) {
                SysConfig entity = new SysConfig();
                entity.setConfigKey(IAiModelGatewayService.POLICY_CONFIG_KEY);
                entity.setConfigName("v7.0 AI 多模型路由与上下文策略");
                entity.setConfigType("json");
                entity.setDescription("场景路由、主备降级、三层上下文记忆及多AI圆桌剧本配置");
                entity.setConfigValue(json);
                sysConfigService.save(entity);
            } else {
                sysConfigService.updateConfigValue(IAiModelGatewayService.POLICY_CONFIG_KEY, json);
            }
        } catch (Exception e) {
            throw new IllegalStateException("保存 AI 高级策略失败: " + e.getMessage(), e);
        }
    }

    public static AiAdvancedPolicyDTO buildDefaultPolicy() {
        AiAdvancedPolicyDTO dto = new AiAdvancedPolicyDTO();

        List<AiAdvancedPolicyDTO.SceneRouteItem> routes = new ArrayList<AiAdvancedPolicyDTO.SceneRouteItem>();
        routes.add(routeItem("TUTOR", "多轮苏格拉底私教", 0.7, 2048));
        routes.add(routeItem("EXPLAIN", "卡片深入讲解", 0.6, 2048));
        routes.add(routeItem("COMPARE", "易混概念对比", 0.5, 2048));
        routes.add(routeItem("FEYNMAN", "费曼自测批改", 0.3, 1536));
        routes.add(routeItem("EXAM_GRADE", "真题简答批改", 0.2, 2048));
        routes.add(routeItem("CARD_CONVERT", "文本/URL 智能制卡", 0.3, 4096));
        routes.add(routeItem("MULTI_AGENT", "多 AI 自主协同讨论", 0.8, 1536));
        dto.setSceneRoutes(routes);

        AiAdvancedPolicyDTO.ContextPolicy ctx = new AiAdvancedPolicyDTO.ContextPolicy();
        ctx.setWindowTurns(10);
        ctx.setAutoSummaryEnabled(true);
        ctx.setSummaryTriggerTurns(8);
        ctx.setRagTopK(3);
        ctx.setInjectLearnerProfile(true);
        ctx.setStreamEnabled(true);
        dto.setContextPolicy(ctx);

        AiAdvancedPolicyDTO.DiscussionPolicy disc = new AiAdvancedPolicyDTO.DiscussionPolicy();
        disc.setEnabled(true);
        disc.setMaxRoundsLimit(6);
        disc.setDefaultRounds(3);
        disc.setMaxSessionTokens(24000);
        disc.setQuotaCostPerTurn(1);
        disc.setScripts(buildDefaultScripts());
        dto.setDiscussionPolicy(disc);

        return dto;
    }

    public static AiAdvancedPolicyDTO normalizePolicy(AiAdvancedPolicyDTO in) {
        AiAdvancedPolicyDTO def = buildDefaultPolicy();
        if (in == null) {
            return def;
        }
        AiAdvancedPolicyDTO out = new AiAdvancedPolicyDTO();

        Map<String, AiAdvancedPolicyDTO.SceneRouteItem> inputRouteMap = new HashMap<String, AiAdvancedPolicyDTO.SceneRouteItem>();
        if (in.getSceneRoutes() != null) {
            for (AiAdvancedPolicyDTO.SceneRouteItem r : in.getSceneRoutes()) {
                if (r != null && !isBlank(r.getScene())) {
                    inputRouteMap.put(r.getScene().trim().toUpperCase(), r);
                }
            }
        }
        List<AiAdvancedPolicyDTO.SceneRouteItem> mergedRoutes = new ArrayList<AiAdvancedPolicyDTO.SceneRouteItem>();
        for (AiAdvancedPolicyDTO.SceneRouteItem base : def.getSceneRoutes()) {
            AiAdvancedPolicyDTO.SceneRouteItem custom = inputRouteMap.get(base.getScene());
            if (custom != null) {
                base.setPrimaryProfileId(custom.getPrimaryProfileId());
                base.setFallbackProfileId(custom.getFallbackProfileId());
                if (custom.getTemperature() != null) {
                    base.setTemperature(Math.max(0.0, Math.min(2.0, custom.getTemperature())));
                }
                if (custom.getMaxTokens() != null) {
                    base.setMaxTokens(Math.max(128, Math.min(32768, custom.getMaxTokens())));
                }
            }
            mergedRoutes.add(base);
        }
        out.setSceneRoutes(mergedRoutes);

        AiAdvancedPolicyDTO.ContextPolicy cIn = in.getContextPolicy() == null ? def.getContextPolicy() : in.getContextPolicy();
        AiAdvancedPolicyDTO.ContextPolicy cOut = new AiAdvancedPolicyDTO.ContextPolicy();
        cOut.setWindowTurns(clamp(cIn.getWindowTurns(), 4, 20, 10));
        cOut.setAutoSummaryEnabled(cIn.isAutoSummaryEnabled());
        cOut.setSummaryTriggerTurns(clamp(cIn.getSummaryTriggerTurns(), 4, 20, 8));
        cOut.setRagTopK(Math.max(0, Math.min(8, cIn.getRagTopK())));
        cOut.setInjectLearnerProfile(cIn.isInjectLearnerProfile());
        cOut.setStreamEnabled(cIn.isStreamEnabled());
        out.setContextPolicy(cOut);

        AiAdvancedPolicyDTO.DiscussionPolicy dIn = in.getDiscussionPolicy() == null ? def.getDiscussionPolicy() : in.getDiscussionPolicy();
        AiAdvancedPolicyDTO.DiscussionPolicy dOut = new AiAdvancedPolicyDTO.DiscussionPolicy();
        dOut.setEnabled(dIn.isEnabled());
        dOut.setMaxRoundsLimit(clamp(dIn.getMaxRoundsLimit(), 2, 8, 6));
        dOut.setDefaultRounds(clamp(dIn.getDefaultRounds(), 2, dOut.getMaxRoundsLimit(), 3));
        dOut.setMaxSessionTokens(clamp(dIn.getMaxSessionTokens(), 2000, 120000, 24000));
        dOut.setQuotaCostPerTurn(clamp(dIn.getQuotaCostPerTurn(), 0, 5, 1));
        dOut.setScripts(dIn.getScripts() != null && !dIn.getScripts().isEmpty()
                ? dIn.getScripts() : def.getDiscussionPolicy().getScripts());
        out.setDiscussionPolicy(dOut);

        return out;
    }

    public static AiAdvancedPolicyDTO.SceneRouteItem findSceneRoute(AiAdvancedPolicyDTO policy, String scene) {
        if (policy == null || policy.getSceneRoutes() == null || isBlank(scene)) {
            return null;
        }
        String key = scene.trim().toUpperCase();
        for (AiAdvancedPolicyDTO.SceneRouteItem r : policy.getSceneRoutes()) {
            if (key.equalsIgnoreCase(r.getScene())) {
                return r;
            }
        }
        return null;
    }

    private static List<AiAdvancedPolicyDTO.DiscussionScriptItem> buildDefaultScripts() {
        List<AiAdvancedPolicyDTO.DiscussionScriptItem> scripts = new ArrayList<AiAdvancedPolicyDTO.DiscussionScriptItem>();

        AiAdvancedPolicyDTO.DiscussionScriptItem trio = new AiAdvancedPolicyDTO.DiscussionScriptItem();
        trio.setCode("EXAM_TRIO");
        trio.setName("命题官 × 私教 × 挑刺专家（三方拆解）");
        trio.setDescription("主讲拆解原理 → 命题官追问变式与陷阱 → 挑刺专家提炼易混对比与记忆口诀");
        List<AiAdvancedPolicyDTO.DiscussionRoleTemplate> trioRoles = new ArrayList<AiAdvancedPolicyDTO.DiscussionRoleTemplate>();
        trioRoles.add(roleTpl("主讲私教", "LECTURER", "你是条理清晰的主讲导师，负责先搭建核心原理框架、给出直观推导或数值案例，并回应其他专家的追问。"));
        trioRoles.add(roleTpl("严厉命题官", "EXAMINER", "你是资深的考研/统考命题专家，善于针对前文讲解提出刁钻的边界条件、反例与常见命题陷阱。"));
        trioRoles.add(roleTpl("记忆总结官", "REVIEWER", "你是擅长归纳提炼的学霸助教，负责指出前两轮中最易混淆的要点，给出对比表或一句话记忆口诀。"));
        trio.setRoles(trioRoles);
        scripts.add(trio);

        AiAdvancedPolicyDTO.DiscussionScriptItem debate = new AiAdvancedPolicyDTO.DiscussionScriptItem();
        debate.setCode("DEBATE");
        debate.setName("正反方思辨辩论室");
        debate.setDescription("正方与反方围绕易混观点/主观辨析题展开交锋，最后凝练标准得分口径");
        List<AiAdvancedPolicyDTO.DiscussionRoleTemplate> debateRoles = new ArrayList<AiAdvancedPolicyDTO.DiscussionRoleTemplate>();
        debateRoles.add(roleTpl("正方辩手", "PRO", "你代表正方立场，紧扣教材定义与正向适用场景进行有理有据的论证，并回应反方质疑。"));
        debateRoles.add(roleTpl("反方质疑者", "CON", "你代表批判与反例视角，专门挑出正方论述中的前提假设漏洞、例外情况与易混误区。"));
        debate.setRoles(debateRoles);
        scripts.add(debate);

        AiAdvancedPolicyDTO.DiscussionScriptItem feynman = new AiAdvancedPolicyDTO.DiscussionScriptItem();
        feynman.setCode("FEYNMAN_DUO");
        feynman.setName("费曼互测演练（AI 学生 × AI 导师）");
        feynman.setDescription("模拟初学者不断追问“为什么”，导师层层剥笋讲透底层逻辑");
        List<AiAdvancedPolicyDTO.DiscussionRoleTemplate> feynmanRoles = new ArrayList<AiAdvancedPolicyDTO.DiscussionRoleTemplate>();
        feynmanRoles.add(roleTpl("好奇初学者", "STUDENT", "你是一名基础薄弱但爱钻牛角尖的备考学生，请用自己的大白话复述理解并故意暴露常见误区，向导师追问“为什么”。"));
        feynmanRoles.add(roleTpl("苏格拉底导师", "MENTOR", "你是耐心且犀利的苏格拉底式导师，精准纠正学生的概念偏差，用生活类比把底层逻辑讲透。"));
        feynman.setRoles(feynmanRoles);
        scripts.add(feynman);

        return scripts;
    }

    private static int clamp(int val, int min, int max, int fallback) {
        if (val == 0 && min > 0) {
            return fallback;
        }
        return Math.max(min, Math.min(max, val));
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static AiAdvancedPolicyDTO.SceneRouteItem routeItem(String scene, String label, double temp, int maxTok) {
        AiAdvancedPolicyDTO.SceneRouteItem item = new AiAdvancedPolicyDTO.SceneRouteItem();
        item.setScene(scene);
        item.setSceneLabel(label);
        item.setTemperature(temp);
        item.setMaxTokens(maxTok);
        return item;
    }

    private static AiAdvancedPolicyDTO.DiscussionRoleTemplate roleTpl(String name, String roleKey, String prompt) {
        AiAdvancedPolicyDTO.DiscussionRoleTemplate r = new AiAdvancedPolicyDTO.DiscussionRoleTemplate();
        r.setName(name);
        r.setRoleKey(roleKey);
        r.setPersonaPrompt(prompt);
        return r;
    }
}
