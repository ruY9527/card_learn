package com.card.learn.module.ai.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.model.dto.AiCardOptimizeDTO;
import com.card.learn.module.ai.model.dto.AiConvertV2DTO;
import com.card.learn.module.ai.model.dto.AiUrlConvertDTO;
import com.card.learn.module.ai.model.dto.AiUsageRecordDTO;
import com.card.learn.module.ai.model.vo.AiCardOptimizeVO;
import com.card.learn.module.ai.model.vo.AiUrlConvertVO;
import com.card.learn.module.ai.service.AiCardOptimizeService;
import com.card.learn.module.ai.service.AiCardService;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.util.CardResourceUrlUtil;
import com.card.learn.module.content.util.SafeUrlFetcher;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * AI 结合文章/视频扩展资料抽卡与卡片优化服务实现（v6.7）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiCardOptimizeServiceImpl implements AiCardOptimizeService {

    private static final int MAX_EXTRA_URLS = 5;
    private static final int MAX_RESOURCE_CONTEXT_CHARS = 5000;
    private static final int MAX_CONVERT_MATERIAL_CHARS = 18000;
    private static final String SCENE_OPTIMIZE = "OPTIMIZE";

    private final IBizCardService cardService;
    private final IBizCardResourceService cardResourceService;
    private final SafeUrlFetcher safeUrlFetcher;
    private final AiCardService aiCardService;
    private final AiConfigService aiConfigService;
    private final AiQuotaService aiQuotaService;
    private final OpenAiCompatibleClient llmClient;
    private final SecurityUtils securityUtils;
    private final ObjectMapper objectMapper;

    @Override
    public AiUrlConvertVO convertFromUrl(AiUrlConvertDTO dto) {
        if (dto == null || dto.getUrl() == null || dto.getUrl().trim().isEmpty()) {
            throw new BusinessException("请提供有效的文章或视频链接");
        }
        SafeUrlFetcher.FetchResult fetched = safeUrlFetcher.fetchContent(dto.getUrl());

        String title = (dto.getTitle() != null && !dto.getTitle().trim().isEmpty())
                ? dto.getTitle().trim()
                : fetched.getTitle();
        String platform = fetched.getPlatform();
        String resourceType = CardResourceUrlUtil.normalizeResourceType(dto.getResourceType(), fetched.getUrl(), platform);
        Integer startSeconds = dto.getStartSeconds() != null ? dto.getStartSeconds() : fetched.getStartSeconds();

        StringBuilder material = new StringBuilder();
        if (title != null && !title.trim().isEmpty()) {
            material.append("来源标题：").append(title.trim()).append("\n");
        }
        if (fetched.getExtractedText() != null && !fetched.getExtractedText().trim().isEmpty()) {
            material.append(fetched.getExtractedText().trim()).append("\n\n");
        }
        if (dto.getSupplementText() != null && !dto.getSupplementText().trim().isEmpty()) {
            material.append("补充笔记/字幕：\n").append(dto.getSupplementText().trim());
        }
        String combinedMaterial = material.toString().trim();
        if (combinedMaterial.length() < 20) {
            throw new BusinessException("未能从该链接提取到足够文本（可能是动态渲染页或视频页），请在补充文本栏粘贴字幕或要点后再抽取");
        }
        if (combinedMaterial.length() > MAX_CONVERT_MATERIAL_CHARS) {
            combinedMaterial = combinedMaterial.substring(0, MAX_CONVERT_MATERIAL_CHARS);
        }

        CardResourceDTO sourceResource = new CardResourceDTO();
        sourceResource.setUrl(fetched.getUrl());
        sourceResource.setTitle(title == null || title.isEmpty() ? platform + " 参考资料" : title);
        sourceResource.setPlatform(platform);
        sourceResource.setResourceType(resourceType);
        sourceResource.setStartSeconds(startSeconds);
        String summary = (fetched.getExtractedSummary() != null && !fetched.getExtractedSummary().trim().isEmpty())
                ? fetched.getExtractedSummary().trim()
                : truncate(combinedMaterial, 500);
        sourceResource.setExtractedSummary(summary);
        sourceResource.setScope(CardResourceUrlUtil.SCOPE_PUBLIC);

        AiConvertV2DTO convertDTO = new AiConvertV2DTO();
        convertDTO.setContent(combinedMaterial);
        convertDTO.setMaxCards(dto.getMaxCards() == null ? 10 : dto.getMaxCards());
        convertDTO.setMode(dto.getMode() == null || dto.getMode().trim().isEmpty() ? "LLM" : dto.getMode());

        List<AiCardDTO> cards = aiCardService.convertTextV2(convertDTO);
        for (AiCardDTO card : cards) {
            card.setResources(Collections.singletonList(copyResource(sourceResource)));
        }

        AiUrlConvertVO vo = new AiUrlConvertVO();
        vo.setSourceResource(sourceResource);
        vo.setFetchStatus(fetched.getStatus());
        vo.setFetchMessage(fetched.getMessage());
        vo.setCards(cards);
        return vo;
    }

    @Override
    public AiCardOptimizeVO optimizeCard(AiCardOptimizeDTO dto) {
        if (dto == null) {
            throw new BusinessException("优化请求参数不能为空");
        }
        Long userId = securityUtils.getCurrentUserId();
        boolean isAdmin = securityUtils.isAdmin();

        String originalFront = dto.getFrontContent() == null ? "" : dto.getFrontContent().trim();
        String originalBack = dto.getBackContent() == null ? "" : dto.getBackContent().trim();
        BizCard card = null;
        if (dto.getCardId() != null) {
            card = cardService.getById(dto.getCardId());
            if (card == null) {
                throw new BusinessException(AppMessages.CARD_NOT_FOUND);
            }
            if (originalFront.isEmpty() && card.getFrontContent() != null) {
                originalFront = card.getFrontContent().trim();
            }
            if (originalBack.isEmpty() && card.getBackContent() != null) {
                originalBack = card.getBackContent().trim();
            }
        }
        if (originalFront.isEmpty() && originalBack.isEmpty()) {
            throw new BusinessException("请至少提供卡片正面或反面内容");
        }

        List<CardResourceDTO> usedResources = collectResources(dto, userId);
        String resourcesContext = buildResourcesContext(usedResources);

        AiCardOptimizeVO vo = new AiCardOptimizeVO();
        vo.setCardId(dto.getCardId());
        vo.setOriginalFrontContent(originalFront);
        vo.setOriginalBackContent(originalBack);
        vo.setUsedResources(usedResources);

        LlmRuntimeConfig config;
        try {
            config = aiConfigService.getRequiredRuntimeConfig();
        } catch (BusinessException e) {
            return buildDegradedOptimizeVO(vo, "AI 模型尚未配置或未开启，已基于参考资料生成基础补充建议：" + e.getMessage());
        }

        boolean quotaConsumed = false;
        if (!isAdmin && userId != null) {
            if (!aiQuotaService.tryConsume(userId)) {
                return buildDegradedOptimizeVO(vo, "今日 AI 配额已用完，已为您保留基础资料整理建议");
            }
            quotaConsumed = true;
        }

        long start = System.currentTimeMillis();
        LlmChatResponse response = null;
        try {
            String userPrompt = AiPromptTemplates.cardOptimizeUserPrompt(
                    originalFront, originalBack, resourcesContext, dto.getFocusHint());
            int maxTokens = Math.max(2048, Math.min(config.getMaxTokens(), 4096));
            response = llmClient.chat(config, LlmChatRequest.of(
                    config.getModel(),
                    AiPromptTemplates.CARD_OPTIMIZE_SYSTEM_PROMPT,
                    userPrompt,
                    maxTokens));

            parseOptimizeJson(response.getContent(), vo, originalFront, originalBack);
            String modelName = (response.getModel() != null && !response.getModel().trim().isEmpty())
                    ? response.getModel() : config.getModel();
            vo.setModelName(modelName);
            vo.setDegraded(Boolean.FALSE);
            recordOptimizeUsage(userId, dto.getCardId(), modelName, response, System.currentTimeMillis() - start, true, null);
            return vo;
        } catch (RuntimeException e) {
            if (quotaConsumed && userId != null) {
                aiQuotaService.refund(userId);
            }
            recordOptimizeUsage(userId, dto.getCardId(), config.getModel(), response,
                    System.currentTimeMillis() - start, false, e.getMessage());
            log.warn("AI card optimization degraded: {}", e.getMessage());
            return buildDegradedOptimizeVO(vo, "AI 优化调用暂时不可用（" + e.getMessage() + "），已降级输出参考资料摘要建议");
        }
    }

    private List<CardResourceDTO> collectResources(AiCardOptimizeDTO dto, Long userId) {
        List<CardResourceDTO> result = new ArrayList<CardResourceDTO>();
        Set<String> seenUrls = new HashSet<String>();

        if (dto.getCardId() != null) {
            List<BizCardResource> visible = cardResourceService.listVisibleEntities(dto.getCardId(), userId);
            Set<Long> filterIds = null;
            if (dto.getResourceIds() != null && !dto.getResourceIds().isEmpty()) {
                filterIds = new HashSet<Long>(dto.getResourceIds());
            }
            for (BizCardResource entity : visible) {
                if (filterIds != null && !filterIds.contains(entity.getResourceId())) {
                    continue;
                }
                if (entity.getUrl() != null && !seenUrls.add(entity.getUrl().trim())) {
                    continue;
                }
                CardResourceDTO item = new CardResourceDTO();
                item.setUrl(entity.getUrl());
                item.setTitle(entity.getTitle());
                item.setPlatform(entity.getPlatform());
                item.setResourceType(entity.getResourceType());
                item.setStartSeconds(entity.getStartSeconds());
                item.setScope(entity.getScope());
                String summary = entity.getExtractedSummary();
                if (summary == null || summary.trim().isEmpty()) {
                    try {
                        SafeUrlFetcher.FetchResult fetched = safeUrlFetcher.fetchContent(entity.getUrl());
                        summary = fetched.getExtractedSummary();
                    } catch (Exception ignored) {
                        summary = "";
                    }
                }
                item.setExtractedSummary(summary);
                result.add(item);
            }
        }

        if (dto.getExtraUrls() != null) {
            int count = 0;
            for (String rawUrl : dto.getExtraUrls()) {
                if (count >= MAX_EXTRA_URLS) {
                    break;
                }
                if (rawUrl == null || rawUrl.trim().isEmpty()) {
                    continue;
                }
                String normalized = CardResourceUrlUtil.validateAndNormalizeUrl(rawUrl);
                if (!seenUrls.add(normalized)) {
                    continue;
                }
                count++;
                SafeUrlFetcher.FetchResult fetched = safeUrlFetcher.fetchContent(normalized);
                CardResourceDTO item = new CardResourceDTO();
                item.setUrl(fetched.getUrl());
                item.setTitle(fetched.getTitle());
                item.setPlatform(fetched.getPlatform());
                item.setResourceType(fetched.getResourceType());
                item.setStartSeconds(fetched.getStartSeconds());
                item.setExtractedSummary(fetched.getExtractedSummary());
                item.setScope(CardResourceUrlUtil.SCOPE_PUBLIC);
                result.add(item);
            }
        }
        return result;
    }

    private String buildResourcesContext(List<CardResourceDTO> resources) {
        if (resources == null || resources.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int idx = 1;
        for (CardResourceDTO r : resources) {
            if (sb.length() >= MAX_RESOURCE_CONTEXT_CHARS) {
                break;
            }
            sb.append("[").append(idx++).append("] ");
            sb.append("[").append(r.getResourceType() == null ? "ARTICLE" : r.getResourceType()).append("/");
            sb.append(r.getPlatform() == null ? "WEB" : r.getPlatform()).append("] ");
            sb.append(r.getTitle() == null ? r.getUrl() : r.getTitle());
            if (r.getStartSeconds() != null && r.getStartSeconds() > 0) {
                sb.append(" (视频起点 ").append(CardResourceUrlUtil.formatTimestamp(r.getStartSeconds())).append(")");
            }
            sb.append("\n");
            if (r.getExtractedSummary() != null && !r.getExtractedSummary().trim().isEmpty()) {
                sb.append("要点：").append(r.getExtractedSummary().trim()).append("\n\n");
            } else {
                sb.append("链接：").append(r.getUrl()).append("\n\n");
            }
        }
        String out = sb.toString().trim();
        return out.length() > MAX_RESOURCE_CONTEXT_CHARS ? out.substring(0, MAX_RESOURCE_CONTEXT_CHARS) : out;
    }

    private void parseOptimizeJson(String rawContent, AiCardOptimizeVO vo, String fallbackFront, String fallbackBack) {
        String jsonText = extractJsonObject(rawContent);
        if (jsonText == null || jsonText.isEmpty()) {
            throw new BusinessException("AI 返回的优化结果格式无法解析");
        }
        try {
            JsonNode root = objectMapper.readTree(jsonText);
            String optFront = textOrDefault(root.path("optimizedFrontContent"), fallbackFront);
            String optBack = textOrDefault(root.path("optimizedBackContent"), fallbackBack);
            vo.setOptimizedFrontContent(optFront);
            vo.setOptimizedBackContent(optBack);
            vo.setOptimizationNotes(readStringArray(root.path("optimizationNotes")));
            vo.setSuggestedTags(readStringArray(root.path("suggestedTags")));

            List<AiCardDTO> subCards = new ArrayList<AiCardDTO>();
            JsonNode subArr = root.path("suggestedSubCards");
            if (subArr.isArray()) {
                for (JsonNode n : subArr) {
                    String f = n.path("frontContent").asText("").trim();
                    String b = n.path("backContent").asText("").trim();
                    if (f.isEmpty() || b.isEmpty()) {
                        continue;
                    }
                    AiCardDTO sub = new AiCardDTO();
                    sub.setFrontContent(f);
                    sub.setBackContent(b);
                    int diff = n.path("difficultyLevel").asInt(3);
                    sub.setDifficultyLevel(Math.max(1, Math.min(5, diff)));
                    sub.setTags(readStringArray(n.path("tags")));
                    sub.setResources(vo.getUsedResources());
                    subCards.add(sub);
                }
            }
            vo.setSuggestedSubCards(subCards);
        } catch (Exception e) {
            throw new BusinessException("解析 AI 优化 JSON 失败: " + e.getMessage());
        }
    }

    private AiCardOptimizeVO buildDegradedOptimizeVO(AiCardOptimizeVO vo, String reason) {
        vo.setDegraded(Boolean.TRUE);
        vo.setDegradeReason(reason);
        vo.setOptimizedFrontContent(vo.getOriginalFrontContent());

        StringBuilder back = new StringBuilder(vo.getOriginalBackContent() == null ? "" : vo.getOriginalBackContent());
        List<String> notes = new ArrayList<String>();
        notes.add(reason);
        if (vo.getUsedResources() != null && !vo.getUsedResources().isEmpty()) {
            StringBuilder refs = new StringBuilder();
            for (CardResourceDTO r : vo.getUsedResources()) {
                if (r.getExtractedSummary() != null && !r.getExtractedSummary().trim().isEmpty()) {
                    refs.append("- **").append(r.getTitle()).append("**：")
                            .append(truncate(r.getExtractedSummary().trim(), 160)).append("\n");
                }
            }
            if (refs.length() > 0) {
                if (back.length() > 0) {
                    back.append("\n\n");
                }
                back.append("### 延伸资料要点补充\n").append(refs.toString().trim());
                notes.add("已从 " + vo.getUsedResources().size() + " 条参考资料中提取摘要作为补充草稿，请按需精简");
            }
        }
        vo.setOptimizedBackContent(back.toString());
        vo.setOptimizationNotes(notes);
        return vo;
    }

    private void recordOptimizeUsage(Long userId, Long cardId, String modelName, LlmChatResponse response,
                                     long latencyMs, boolean success, String errorMsg) {
        AiUsageRecordDTO record = new AiUsageRecordDTO();
        record.setUserId(userId);
        record.setScene(SCENE_OPTIMIZE);
        record.setCardId(cardId);
        record.setModelName(modelName);
        if (response != null) {
            record.setPromptTokens(response.getPromptTokens());
            record.setCompletionTokens(response.getCompletionTokens());
            record.setTotalTokens(response.getTotalTokens());
        }
        record.setLatencyMs((int) Math.min(Integer.MAX_VALUE, latencyMs));
        record.setCacheHit(Boolean.FALSE);
        record.setSuccess(success);
        record.setErrorMsg(errorMsg);
        aiQuotaService.recordUsage(record);
    }

    private static String extractJsonObject(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        int first = trimmed.indexOf('{');
        int last = trimmed.lastIndexOf('}');
        if (first >= 0 && last > first) {
            return trimmed.substring(first, last + 1);
        }
        return "";
    }

    private static String textOrDefault(JsonNode node, String fallback) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return fallback;
        }
        String text = node.asText("").trim();
        return text.isEmpty() ? fallback : text;
    }

    private static List<String> readStringArray(JsonNode node) {
        List<String> list = new ArrayList<String>();
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                String v = item.asText("").trim();
                if (!v.isEmpty()) {
                    list.add(v);
                }
            }
        }
        return list;
    }

    private static CardResourceDTO copyResource(CardResourceDTO src) {
        CardResourceDTO dst = new CardResourceDTO();
        dst.setUrl(src.getUrl());
        dst.setTitle(src.getTitle());
        dst.setPlatform(src.getPlatform());
        dst.setResourceType(src.getResourceType());
        dst.setStartSeconds(src.getStartSeconds());
        dst.setExtractedSummary(src.getExtractedSummary());
        dst.setScope(src.getScope());
        dst.setSortOrder(src.getSortOrder());
        return dst;
    }

    private static String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text == null ? "" : text;
        }
        return text.substring(0, maxLen) + "...";
    }
}
