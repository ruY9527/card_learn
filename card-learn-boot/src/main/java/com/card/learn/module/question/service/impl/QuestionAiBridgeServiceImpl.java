package com.card.learn.module.question.service.impl;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.question.model.dto.QuestionAiGenerateDTO;
import com.card.learn.module.question.model.dto.QuestionCardRelDTO;
import com.card.learn.module.question.model.dto.QuestionOptionDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.dto.QuestionSourceSaveDTO;
import com.card.learn.module.question.model.vo.GeneratedCardDraftVO;
import com.card.learn.module.question.model.vo.QuestionSourceVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import com.card.learn.module.question.service.IQuestionAiBridgeService;
import com.card.learn.module.question.service.IQuestionBankService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 「卡 ↔ 题」AI 双向内容生产服务实现（复用 v7.0 多模型网关与主备容灾，v7.3）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionAiBridgeServiceImpl implements IQuestionAiBridgeService {

    private static final String AI_SOURCE_NAME = "AI 依卡智能出题集";

    private final IAiModelGatewayService aiModelGatewayService;
    private final IBizCardService cardService;
    private final IBizSubjectService subjectService;
    private final IQuestionBankService questionBankService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<QuestionSaveDTO> generateQuestionsFromCard(Long userId, QuestionAiGenerateDTO dto) {
        if (dto == null || dto.getCardId() == null) {
            throw new BusinessException("请指定源知识卡片 ID");
        }
        BizCard card = cardService.getById(dto.getCardId());
        if (card == null) {
            throw new BusinessException("源知识卡片不存在");
        }
        int count = dto.getCount() == null ? 2 : Math.max(1, Math.min(3, dto.getCount()));
        String qType = StringUtils.hasText(dto.getQuestionType())
                ? dto.getQuestionType().trim().toUpperCase(Locale.ROOT) : "SINGLE";
        BizSubject subject = card.getSubjectId() != null ? subjectService.getById(card.getSubjectId()) : null;
        String subjectName = subject != null ? subject.getSubjectName() : "综合科目";

        String systemPrompt = "你是一名严谨的考研与学科命题专家。请根据给定的知识卡片，出 " + count
                + " 道高质量原创练习题（题型：" + qType + "），严格输出合法 JSON 数组，不要包含任何多余说明文字。"
                + "每个元素必须包含字段：stem(题干字符串，支持Markdown/LaTeX)、options(数组，每项含key如A/B/C/D和text；若是JUDGE/ESSAY/FILL_BLANK可为空数组)、"
                + "answer(标准答案，单选如A，多选如A,C，判断填正确或错误)、analysis(详细考点解析与干扰项辨析)、difficultyLevel(1到5整数)。";

        String userPrompt = "【所属科目】" + subjectName + "\n"
                + "【卡片正面】" + (card.getFrontContent() == null ? "" : card.getFrontContent()) + "\n"
                + "【卡片反面】" + (card.getBackContent() == null ? "" : card.getBackContent()) + "\n"
                + "请生成 " + count + " 道 " + qType + " 题并严格返回 JSON 数组。";

        IAiModelGatewayService.RoutedChatResult routed = callGateway("question_gen", systemPrompt, userPrompt);
        String rawJson = extractJsonPayload(routed.getResponse() != null ? routed.getResponse().getContent() : "");
        List<QuestionSaveDTO> drafts = parseGeneratedQuestions(rawJson, card, qType);
        if (drafts.isEmpty()) {
            throw new BusinessException("AI 返回的题目格式无法解析，请稍后重试");
        }

        if (Boolean.TRUE.equals(dto.getPersist())) {
            Long aiSourceId = ensureAiVariantSource(userId);
            int year = LocalDate.now().getYear();
            for (QuestionSaveDTO draft : drafts) {
                draft.setSourceId(aiSourceId);
                draft.setSourceYear(year);
                draft.setSourceDetail("AI 基于知识卡 #" + card.getCardId() + " 智能生成（" + routed.getModelName() + "）");
                draft.setVariationType("ORIGINAL");
                QuestionCardRelDTO rel = new QuestionCardRelDTO();
                rel.setCardId(card.getCardId());
                rel.setRelationRole("PRIMARY");
                rel.setWeight(BigDecimal.ONE);
                rel.setRelationNote("由本知识卡 AI 直接出题生成");
                rel.setLinkSource("AI_MATCH");
                rel.setAuditStatus("APPROVED");
                rel.setSortOrder(0);
                draft.setCardLinks(Collections.singletonList(rel));
                try {
                    questionBankService.createQuestion(userId, draft);
                } catch (BusinessException dupEx) {
                    log.warn("Skip duplicate AI generated question: {}", dupEx.getMessage());
                }
            }
        }
        return drafts;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GeneratedCardDraftVO generateCardFromQuestion(Long userId, boolean isAdmin, QuestionAiGenerateDTO dto) {
        if (dto == null || dto.getQuestionId() == null) {
            throw new BusinessException("请指定源题目 ID");
        }
        QuestionVO q = questionBankService.getQuestionDetail(dto.getQuestionId(), userId, true);
        String cardType = "CLOZE".equalsIgnoreCase(dto.getCardType()) ? "CLOZE" : "QA";

        String systemPrompt = "你是一名顶尖的备考记忆专家。请根据给定题目与解析，提炼 1 张高密度、适合间隔重复记忆的知识卡片，严格输出合法 JSON 对象，不要附加多余文字。"
                + "字段必须包含：frontContent(正面提问；若cardType=CLOZE则包含1~2个{{c1::关键词}}挖空)、"
                + "backContent(背面结构化要点、速记口诀与易错辨析，支持Markdown/LaTeX)、"
                + "difficultyLevel(1到5整数)、relationNote(一句话说明该卡片与原题的考点映射)。";

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("【所属科目】").append(q.getSubjectName() == null ? "综合" : q.getSubjectName()).append('\n');
        userPrompt.append("【目标卡型】").append(cardType).append('\n');
        userPrompt.append("【题目题干】").append(q.getStem()).append('\n');
        if (q.getOptions() != null && !q.getOptions().isEmpty()) {
            userPrompt.append("【选项】\n");
            for (QuestionOptionDTO opt : q.getOptions()) {
                userPrompt.append(opt.getKey()).append(". ").append(opt.getText()).append('\n');
            }
        }
        userPrompt.append("【参考答案】").append(q.getAnswer()).append('\n');
        if (StringUtils.hasText(q.getAnalysis())) {
            userPrompt.append("【详细解析】").append(q.getAnalysis()).append('\n');
        }
        userPrompt.append("请严格返回 JSON 对象。");

        IAiModelGatewayService.RoutedChatResult routed = callGateway("card_gen", systemPrompt, userPrompt.toString());
        String rawJson = extractJsonPayload(routed.getResponse() != null ? routed.getResponse().getContent() : "");
        GeneratedCardDraftVO draft = parseGeneratedCard(rawJson, q, cardType, routed.getModelName());

        if (Boolean.TRUE.equals(dto.getPersist())) {
            BizCard card = new BizCard();
            card.setSubjectId(q.getSubjectId());
            card.setChapterId(q.getChapterId());
            card.setCardType(draft.getCardType());
            card.setFrontContent(draft.getFrontContent());
            card.setBackContent(draft.getBackContent());
            card.setDifficultyLevel(draft.getDifficultyLevel());
            card.setCreateBy(userId);
            card.setAuditStatus("1");
            Long cardId = cardService.validateAndSave(card);
            draft.setCardId(cardId);

            QuestionCardRelDTO rel = new QuestionCardRelDTO();
            rel.setCardId(cardId);
            rel.setRelationRole("PRIMARY");
            rel.setWeight(BigDecimal.ONE);
            rel.setRelationNote(StringUtils.hasText(draft.getRelationNote())
                    ? draft.getRelationNote() : "由本题 AI 提炼生成的核心知识卡");
            rel.setLinkSource("WRONG_TO_CARD");
            rel.setAuditStatus("APPROVED");
            rel.setSortOrder(0);
            questionBankService.upsertCardRelation(q.getQuestionId(), userId, rel);
        }
        return draft;
    }

    private IAiModelGatewayService.RoutedChatResult callGateway(String scene, String systemPrompt, String userPrompt) {
        try {
            return aiModelGatewayService.executeWithFallback(
                    scene,
                    null,
                    true,
                    candidate -> LlmChatRequest.of(
                            candidate.getRuntimeConfig().getModel(),
                            systemPrompt,
                            userPrompt,
                            candidate.getSceneMaxTokens() != null ? candidate.getSceneMaxTokens() : 2048
                    )
            );
        } catch (BusinessException ex) {
            throw new BusinessException("AI 生成暂不可用（" + ex.getMessage() + "），请先在管理后台「AI 配置」启用可用模型");
        } catch (Exception ex) {
            log.warn("AI bridge call failed: {}", ex.getMessage());
            throw new BusinessException("AI 模型调用失败，请检查模型配置或稍后重试");
        }
    }

    private Long ensureAiVariantSource(Long userId) {
        List<QuestionSourceVO> existing = questionBankService.listSources(null, "AI_VARIANT", AI_SOURCE_NAME, false);
        if (existing != null) {
            for (QuestionSourceVO src : existing) {
                if (AI_SOURCE_NAME.equals(src.getSourceName())) {
                    return src.getSourceId();
                }
            }
        }
        QuestionSourceSaveDTO create = new QuestionSourceSaveDTO();
        create.setSourceType("AI_VARIANT");
        create.setStageCode("KAOYAN");
        create.setSourceName(AI_SOURCE_NAME);
        create.setExamYear(LocalDate.now().getYear());
        create.setOrganization("Card Learn AI 教研引擎");
        create.setEditionOrRegion("智能生成");
        create.setAuthorityLevel(3);
        create.setDescription("基于知识卡片自动生成的随堂巩固与变式练习题集合");
        create.setStatus("0");
        return questionBankService.createSource(userId, create).getSourceId();
    }

    public static String extractJsonPayload(String content) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        String trimmed = content.trim();
        int fenceStart = trimmed.indexOf("```");
        if (fenceStart >= 0) {
            int lineEnd = trimmed.indexOf('\n', fenceStart);
            int fenceEnd = trimmed.lastIndexOf("```");
            if (lineEnd > fenceStart && fenceEnd > lineEnd) {
                trimmed = trimmed.substring(lineEnd + 1, fenceEnd).trim();
            }
        }
        return trimmed;
    }

    private List<QuestionSaveDTO> parseGeneratedQuestions(String rawJson, BizCard card, String fallbackType) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            if (!root.isArray() && root.has("questions") && root.get("questions").isArray()) {
                root = root.get("questions");
            }
            if (!root.isArray()) {
                return Collections.emptyList();
            }
            List<QuestionSaveDTO> list = new ArrayList<QuestionSaveDTO>();
            for (JsonNode node : root) {
                String stem = node.path("stem").asText("").trim();
                String answer = node.path("answer").asText("").trim();
                if (!StringUtils.hasText(stem) || !StringUtils.hasText(answer)) {
                    continue;
                }
                QuestionSaveDTO q = new QuestionSaveDTO();
                q.setSubjectId(card.getSubjectId());
                q.setChapterId(card.getChapterId());
                q.setQuestionType(fallbackType);
                q.setStem(stem);
                q.setAnswer(answer);
                q.setAnalysis(node.path("analysis").asText("").trim());
                int diff = node.path("difficultyLevel").asInt(card.getDifficultyLevel() == null ? 3 : card.getDifficultyLevel());
                q.setDifficultyLevel(Math.max(1, Math.min(5, diff)));

                List<QuestionOptionDTO> opts = new ArrayList<QuestionOptionDTO>();
                JsonNode optNode = node.get("options");
                if (optNode != null && optNode.isArray()) {
                    for (JsonNode item : optNode) {
                        String key = item.path("key").asText("").trim();
                        String text = item.path("text").asText("").trim();
                        if (StringUtils.hasText(key) && StringUtils.hasText(text)) {
                            QuestionOptionDTO opt = new QuestionOptionDTO();
                            opt.setKey(key.toUpperCase(Locale.ROOT));
                            opt.setText(text);
                            opts.add(opt);
                        }
                    }
                }
                q.setOptions(opts);
                list.add(q);
            }
            return list;
        } catch (Exception ex) {
            log.warn("Failed to parse AI questions JSON: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private GeneratedCardDraftVO parseGeneratedCard(String rawJson, QuestionVO q, String cardType, String modelName) {
        try {
            JsonNode node = objectMapper.readTree(rawJson);
            String front = node.path("frontContent").asText("").trim();
            String back = node.path("backContent").asText("").trim();
            if (!StringUtils.hasText(front) || !StringUtils.hasText(back)) {
                throw new BusinessException("AI 返回的卡片内容不完整，请重试");
            }
            GeneratedCardDraftVO vo = new GeneratedCardDraftVO();
            vo.setSubjectId(q.getSubjectId());
            vo.setCardType(cardType);
            vo.setFrontContent(front);
            vo.setBackContent(back);
            int diff = node.path("difficultyLevel").asInt(q.getDifficultyLevel() == null ? 3 : q.getDifficultyLevel());
            vo.setDifficultyLevel(Math.max(1, Math.min(5, diff)));
            vo.setRelationNote(node.path("relationNote").asText("").trim());
            vo.setModelName(modelName);
            return vo;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed to parse AI card JSON: {}", ex.getMessage());
            throw new BusinessException("AI 返回的知识卡 JSON 解析失败，请重试");
        }
    }
}
