package com.card.learn.module.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.service.IExamPaperService;
import com.card.learn.module.question.mapper.BizExamPaperQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.model.dto.PaperImportFromBankDTO;
import com.card.learn.module.question.model.dto.QuestionCardRelDTO;
import com.card.learn.module.question.model.dto.QuestionImportDTO;
import com.card.learn.module.question.model.dto.QuestionRelAuditBatchDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.entity.BizExamPaperQuestion;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionImportPreviewVO;
import com.card.learn.module.question.support.QuestionGradingSupport;
import com.card.learn.module.question.support.QuestionHydrationSupport;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 题卡关联管理、智能推卡、批量导题预演与试卷选题组卷组件
 */
@Component
@RequiredArgsConstructor
public class QuestionImportAndLinkHelper {

    private final BizQuestionMapper questionMapper;
    private final BizQuestionCardRelMapper cardRelMapper;
    private final BizExamPaperQuestionMapper paperQuestionMapper;
    private final IBizCardService cardService;
    private final IExamPaperService examPaperService;
    private final QuestionHydrationSupport hydrationSupport;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public QuestionCardLinkVO upsertCardRelation(Long questionId, Long userId, QuestionCardRelDTO dto) {
        if (questionMapper.selectById(questionId) == null) {
            throw new BusinessException("题目不存在");
        }
        if (dto == null || dto.getCardId() == null) {
            throw new BusinessException("请选择要关联的知识卡片");
        }
        if (cardService.getById(dto.getCardId()) == null) {
            throw new BusinessException("关联的知识卡片不存在");
        }
        String role = hydrationSupport.normalizeRole(dto.getRelationRole());
        String optionKey = hydrationSupport.normalizeOptionKey(dto.getOptionKey());

        BizQuestionCardRel existing = cardRelMapper.selectOne(new LambdaQueryWrapper<BizQuestionCardRel>()
                .eq(BizQuestionCardRel::getQuestionId, questionId)
                .eq(BizQuestionCardRel::getCardId, dto.getCardId())
                .eq(BizQuestionCardRel::getOptionKey, optionKey)
                .last("LIMIT 1"));

        BizQuestionCardRel rel = existing != null ? existing : new BizQuestionCardRel();
        rel.setQuestionId(questionId);
        rel.setCardId(dto.getCardId());
        rel.setRelationRole(role);
        rel.setOptionKey(optionKey);
        rel.setWeight(dto.getWeight() != null ? dto.getWeight() : BigDecimal.ONE);
        rel.setRelationNote(dto.getRelationNote() != null ? dto.getRelationNote().trim() : null);
        rel.setLinkSource(StringUtils.hasText(dto.getLinkSource()) ? dto.getLinkSource().trim().toUpperCase(Locale.ROOT) : "MANUAL");
        rel.setAuditStatus(StringUtils.hasText(dto.getAuditStatus()) ? dto.getAuditStatus().trim().toUpperCase(Locale.ROOT) : "APPROVED");
        rel.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);

        if (existing == null) {
            rel.setCreateBy(userId);
            cardRelMapper.insert(rel);
        } else {
            cardRelMapper.updateById(rel);
        }
        return hydrationSupport.hydrateCardLinks(Collections.singletonList(rel), userId, false).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteCardRelation(Long relId) {
        if (cardRelMapper.selectById(relId) == null) {
            throw new BusinessException("题卡关联记录不存在");
        }
        cardRelMapper.deleteById(relId);
    }

    public Page<QuestionCardLinkVO> pagePendingRelations(Integer pageNum, Integer pageSize) {
        int safePage = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int safeSize = (pageSize == null || pageSize < 1) ? 15 : Math.min(pageSize, 100);
        IPage<BizQuestionCardRel> raw = cardRelMapper.selectPage(new Page<BizQuestionCardRel>(safePage, safeSize),
                new LambdaQueryWrapper<BizQuestionCardRel>()
                        .eq(BizQuestionCardRel::getAuditStatus, "PENDING")
                        .orderByDesc(BizQuestionCardRel::getWeight)
                        .orderByDesc(BizQuestionCardRel::getRelId));
        Page<QuestionCardLinkVO> result = new Page<QuestionCardLinkVO>(raw.getCurrent(), raw.getSize(), raw.getTotal());
        result.setRecords(hydrationSupport.hydrateCardLinks(raw.getRecords(), null, true));
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchAuditRelations(QuestionRelAuditBatchDTO dto) {
        if (dto == null || dto.getRelIds() == null || dto.getRelIds().isEmpty()) {
            throw new BusinessException("请至少选择一条待审核关联记录");
        }
        String status = dto.getAuditStatus() == null ? "" : dto.getAuditStatus().trim().toUpperCase(Locale.ROOT);
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new BusinessException("审核状态仅支持 APPROVED 或 REJECTED");
        }
        List<BizQuestionCardRel> rels = cardRelMapper.selectBatchIds(dto.getRelIds());
        int updated = 0;
        if (rels != null) {
            for (BizQuestionCardRel rel : rels) {
                rel.setAuditStatus(status);
                cardRelMapper.updateById(rel);
                updated++;
            }
        }
        return updated;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<QuestionCardLinkVO> suggestCardLinks(Long questionId, int limit, boolean persistPending, Long userId) {
        BizQuestion question = questionMapper.selectById(questionId);
        if (question == null) {
            throw new BusinessException("题目不存在");
        }
        int safeLimit = limit <= 0 ? 5 : Math.min(limit, 10);

        StringBuilder qText = new StringBuilder();
        if (question.getStem() != null) {
            qText.append(question.getStem()).append(' ');
        }
        if (question.getOptionsJson() != null) {
            qText.append(question.getOptionsJson()).append(' ');
        }
        if (question.getAnalysis() != null) {
            qText.append(question.getAnalysis());
        }
        String combinedQuestionText = qText.toString().toLowerCase(Locale.ROOT);
        Set<String> questionTokens = QuestionGradingSupport.extractTokens(combinedQuestionText);

        LambdaQueryWrapper<BizCard> cardQw = new LambdaQueryWrapper<BizCard>();
        if (question.getSubjectId() != null) {
            cardQw.eq(BizCard::getSubjectId, question.getSubjectId());
        }
        cardQw.and(w -> w.isNull(BizCard::getAuditStatus).or().eq(BizCard::getAuditStatus, "1"));
        List<BizCard> candidates = cardService.list(cardQw);
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        List<BizQuestionCardRel> existingRels = cardRelMapper.selectList(
                new LambdaQueryWrapper<BizQuestionCardRel>().eq(BizQuestionCardRel::getQuestionId, questionId));
        Set<Long> linkedCardIds = new HashSet<Long>();
        for (BizQuestionCardRel rel : existingRels) {
            linkedCardIds.add(rel.getCardId());
        }

        List<QuestionGradingSupport.ScoredCardCandidate> scored = new ArrayList<QuestionGradingSupport.ScoredCardCandidate>();
        for (BizCard card : candidates) {
            if (linkedCardIds.contains(card.getCardId())) {
                continue;
            }
            QuestionGradingSupport.ScoredCardCandidate sc = QuestionGradingSupport.scoreCardMatch(
                    card, combinedQuestionText, questionTokens);
            if (sc != null && sc.score > 0.08) {
                scored.add(sc);
            }
        }
        Collections.sort(scored, new Comparator<QuestionGradingSupport.ScoredCardCandidate>() {
            @Override
            public int compare(QuestionGradingSupport.ScoredCardCandidate a, QuestionGradingSupport.ScoredCardCandidate b) {
                return Double.compare(b.score, a.score);
            }
        });

        Map<Long, String> subjectMap = hydrationSupport.loadSubjectNameMap();
        List<QuestionCardLinkVO> suggestions = new ArrayList<QuestionCardLinkVO>();
        int count = Math.min(safeLimit, scored.size());
        for (int i = 0; i < count; i++) {
            QuestionGradingSupport.ScoredCardCandidate item = scored.get(i);
            BigDecimal weight = BigDecimal.valueOf(Math.min(0.96, Math.max(0.45, item.score)))
                    .setScale(2, RoundingMode.HALF_UP);
            String role = (i == 0 && linkedCardIds.isEmpty()) ? "PRIMARY" : "SECONDARY";
            String note = item.matchedKeywords.isEmpty()
                    ? "题干与卡片主题高度相关"
                    : "命中关键词：" + String.join("、", item.matchedKeywords);

            Long relId = null;
            if (persistPending) {
                BizQuestionCardRel rel = new BizQuestionCardRel();
                rel.setQuestionId(questionId);
                rel.setCardId(item.card.getCardId());
                rel.setRelationRole(role);
                rel.setOptionKey("");
                rel.setWeight(weight);
                rel.setRelationNote(note);
                rel.setLinkSource("AI_MATCH");
                rel.setAuditStatus("PENDING");
                rel.setSortOrder(i);
                rel.setCreateBy(userId);
                cardRelMapper.insert(rel);
                relId = rel.getRelId();
            }

            QuestionCardLinkVO vo = new QuestionCardLinkVO();
            vo.setRelId(relId);
            vo.setQuestionId(questionId);
            vo.setCardId(item.card.getCardId());
            vo.setCardFront(item.card.getFrontContent());
            vo.setCardBack(item.card.getBackContent());
            vo.setCardType(item.card.getCardType());
            vo.setSubjectId(item.card.getSubjectId());
            vo.setSubjectName(subjectMap.get(item.card.getSubjectId()));
            vo.setCardDifficulty(item.card.getDifficultyLevel());
            vo.setRelationRole(role);
            vo.setOptionKey("");
            vo.setWeight(weight);
            vo.setRelationNote(note);
            vo.setLinkSource("AI_MATCH");
            vo.setAuditStatus(persistPending ? "PENDING" : "SUGGESTED");
            vo.setSortOrder(i);
            suggestions.add(vo);
        }
        return suggestions;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Integer> batchSuggestUnlinkedQuestions(Long subjectId, int maxQuestions, Long userId) {
        int safeLimit = maxQuestions <= 0 ? 30 : Math.min(maxQuestions, 100);
        List<Long> unlinkedIds = questionMapper.selectUnlinkedQuestionIds(subjectId, safeLimit);
        int processed = 0;
        int totalSuggestions = 0;
        if (unlinkedIds != null) {
            for (Long qid : unlinkedIds) {
                totalSuggestions += suggestCardLinks(qid, 2, true, userId).size();
                processed++;
            }
        }
        Map<String, Integer> result = new HashMap<String, Integer>();
        result.put("processedQuestions", processed);
        result.put("createdSuggestions", totalSuggestions);
        return result;
    }

    public Map<Long, Integer> countQuestionsByCardIds(List<Long> cardIds) {
        if (cardIds == null || cardIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = cardRelMapper.countQuestionsByCardIds(cardIds);
        Map<Long, Integer> result = new HashMap<Long, Integer>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object cid = row.get("cardId");
                Object cnt = row.get("cnt");
                if (cid != null && cnt != null) {
                    result.put(Long.valueOf(cid.toString()), Integer.valueOf(cnt.toString()));
                }
            }
        }
        return result;
    }

    public QuestionImportPreviewVO previewImport(QuestionImportDTO dto) {
        return evaluateImportItems(parseImportPayload(dto));
    }

    @Transactional(rollbackFor = Exception.class)
    public QuestionImportPreviewVO commitImport(Long userId, QuestionImportDTO dto,
                                                Function<QuestionSaveDTO, Long> creator) {
        QuestionImportPreviewVO preview = evaluateImportItems(parseImportPayload(dto));
        int imported = 0;
        int suggested = 0;
        boolean autoSuggest = dto != null && Boolean.TRUE.equals(dto.getAutoSuggestCards());

        for (QuestionImportPreviewVO.ImportItemResult item : preview.getItems()) {
            if (!"READY".equals(item.getStatus()) || item.getQuestion() == null) {
                continue;
            }
            Long createdId = creator.apply(item.getQuestion());
            item.setStatus("IMPORTED");
            item.setMessage("导入成功 #" + createdId);
            imported++;
            if (autoSuggest && (item.getQuestion().getCardLinks() == null || item.getQuestion().getCardLinks().isEmpty())) {
                suggested += suggestCardLinks(createdId, 2, true, userId).size();
            }
        }
        preview.setImportedCount(imported);
        preview.setSuggestedLinksCount(suggested);
        return preview;
    }

    @Transactional(rollbackFor = Exception.class)
    public int importQuestionsToExamPaper(Long paperId, PaperImportFromBankDTO dto) {
        if (paperId == null) {
            throw new BusinessException("请指定目标试卷 ID");
        }
        if (dto == null || dto.getQuestionIds() == null || dto.getQuestionIds().isEmpty()) {
            throw new BusinessException("请至少选择一道题库题目");
        }
        List<BizQuestion> questions = questionMapper.selectBatchIds(dto.getQuestionIds());
        if (questions == null || questions.isEmpty()) {
            throw new BusinessException("未找到选中的题库题目");
        }
        Map<Long, BizQuestion> qMap = new HashMap<Long, BizQuestion>();
        for (BizQuestion q : questions) {
            qMap.put(q.getQuestionId(), q);
        }

        List<BizQuestionCardRel> rels = cardRelMapper.selectByQuestionIds(dto.getQuestionIds(), true);
        Map<Long, Long> primaryCardMap = new HashMap<Long, Long>();
        if (rels != null) {
            for (BizQuestionCardRel r : rels) {
                if (!primaryCardMap.containsKey(r.getQuestionId()) || "PRIMARY".equals(r.getRelationRole())) {
                    primaryCardMap.put(r.getQuestionId(), r.getCardId());
                }
            }
        }

        BigDecimal score = dto.getDefaultScore() != null && dto.getDefaultScore().compareTo(BigDecimal.ZERO) > 0
                ? dto.getDefaultScore() : new BigDecimal("2.0");
        List<ExamQuestionSaveDTO> toAdd = new ArrayList<ExamQuestionSaveDTO>();
        List<Long> orderedIds = new ArrayList<Long>();
        for (Long qid : dto.getQuestionIds()) {
            BizQuestion q = qMap.get(qid);
            if (q == null) {
                continue;
            }
            ExamQuestionSaveDTO eq = new ExamQuestionSaveDTO();
            eq.setSubjectId(q.getSubjectId());
            eq.setChapterId(q.getChapterId());
            eq.setRelatedCardId(primaryCardMap.get(qid));
            eq.setQuestionType(mapBankTypeToExamType(q.getQuestionType()));
            eq.setStem(q.getStem());
            eq.setOptionsJson(q.getOptionsJson());
            eq.setAnswer(q.getAnswer());
            eq.setAnalysis(q.getAnalysis());
            eq.setScore(score);
            toAdd.add(eq);
            orderedIds.add(qid);
        }
        int added = examPaperService.addQuestions(paperId, toAdd);

        Long existingCnt = paperQuestionMapper.selectCount(new LambdaQueryWrapper<BizExamPaperQuestion>()
                .eq(BizExamPaperQuestion::getPaperId, paperId));
        int baseNo = existingCnt == null ? 0 : existingCnt.intValue();
        for (int i = 0; i < orderedIds.size(); i++) {
            Long qid = orderedIds.get(i);
            Long exists = paperQuestionMapper.selectCount(new LambdaQueryWrapper<BizExamPaperQuestion>()
                    .eq(BizExamPaperQuestion::getPaperId, paperId)
                    .eq(BizExamPaperQuestion::getQuestionId, qid));
            if (exists == null || exists == 0) {
                BizExamPaperQuestion link = new BizExamPaperQuestion();
                link.setPaperId(paperId);
                link.setQuestionId(qid);
                link.setQuestionNo(baseNo + i + 1);
                link.setScore(score);
                link.setSectionTitle(dto.getSectionTitle());
                paperQuestionMapper.insert(link);
            }
        }
        return added;
    }

    private List<QuestionSaveDTO> parseImportPayload(QuestionImportDTO dto) {
        if (dto == null) {
            throw new BusinessException("导入参数不能为空");
        }
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            for (QuestionSaveDTO item : dto.getItems()) {
                if (item.getSubjectId() == null) {
                    item.setSubjectId(dto.getDefaultSubjectId());
                }
                if (item.getSourceId() == null) {
                    item.setSourceId(dto.getDefaultSourceId());
                }
            }
            return dto.getItems();
        }
        if (!StringUtils.hasText(dto.getRawContent())) {
            throw new BusinessException("请粘贴要导入的 JSON 或 Markdown 题目内容");
        }
        String fmt = dto.getFormat() == null ? "JSON" : dto.getFormat().trim().toUpperCase(Locale.ROOT);
        if ("MARKDOWN".equals(fmt)) {
            return QuestionGradingSupport.parseMarkdownQuestions(
                    dto.getRawContent(), dto.getDefaultSubjectId(), dto.getDefaultSourceId());
        }
        try {
            List<QuestionSaveDTO> list = objectMapper.readValue(
                    dto.getRawContent().trim(),
                    new TypeReference<List<QuestionSaveDTO>>() {
                    });
            for (QuestionSaveDTO item : list) {
                if (item.getSubjectId() == null) {
                    item.setSubjectId(dto.getDefaultSubjectId());
                }
                if (item.getSourceId() == null) {
                    item.setSourceId(dto.getDefaultSourceId());
                }
                if (!StringUtils.hasText(item.getQuestionType())) {
                    item.setQuestionType("SINGLE");
                }
            }
            return list;
        } catch (Exception ex) {
            throw new BusinessException("JSON 格式解析失败，请确认是题目对象数组：" + ex.getMessage());
        }
    }

    private QuestionImportPreviewVO evaluateImportItems(List<QuestionSaveDTO> items) {
        QuestionImportPreviewVO vo = new QuestionImportPreviewVO();
        List<QuestionImportPreviewVO.ImportItemResult> results = new ArrayList<QuestionImportPreviewVO.ImportItemResult>();
        Set<String> seenInBatch = new HashSet<String>();
        int ready = 0;
        int duplicate = 0;
        int invalid = 0;

        for (int i = 0; i < items.size(); i++) {
            QuestionSaveDTO item = items.get(i);
            QuestionImportPreviewVO.ImportItemResult r = new QuestionImportPreviewVO.ImportItemResult();
            r.setIndex(i + 1);
            r.setQuestion(item);
            if (item == null || item.getSubjectId() == null || !StringUtils.hasText(item.getStem()) || !StringUtils.hasText(item.getAnswer())) {
                r.setStatus("INVALID");
                r.setMessage("缺少必填字段（科目 / 题干 / 答案）");
                invalid++;
            } else {
                String optionsJson = hydrationSupport.resolveOptionsJson(item);
                String hash = QuestionGradingSupport.computeContentHash(item.getSubjectId(), item.getStem(), optionsJson);
                String batchKey = item.getSubjectId() + ":" + hash;
                Long dbDup = questionMapper.selectCount(new LambdaQueryWrapper<BizQuestion>()
                        .eq(BizQuestion::getSubjectId, item.getSubjectId())
                        .eq(BizQuestion::getContentHash, hash));
                if ((dbDup != null && dbDup > 0) || !seenInBatch.add(batchKey)) {
                    r.setStatus("DUPLICATE");
                    r.setMessage("题库或本批次中已存在相同题目（已自动跳过）");
                    duplicate++;
                } else {
                    r.setStatus("READY");
                    r.setMessage("校验通过，可导入");
                    ready++;
                }
            }
            results.add(r);
        }

        vo.setTotalParsed(items.size());
        vo.setReadyCount(ready);
        vo.setDuplicateCount(duplicate);
        vo.setInvalidCount(invalid);
        vo.setImportedCount(0);
        vo.setSuggestedLinksCount(0);
        vo.setItems(results);
        return vo;
    }

    private String mapBankTypeToExamType(String bankType) {
        if ("MULTIPLE".equalsIgnoreCase(bankType)) {
            return "MULTIPLE";
        }
        if ("SINGLE".equalsIgnoreCase(bankType) || "JUDGE".equalsIgnoreCase(bankType)) {
            return "SINGLE";
        }
        return "ESSAY";
    }
}
