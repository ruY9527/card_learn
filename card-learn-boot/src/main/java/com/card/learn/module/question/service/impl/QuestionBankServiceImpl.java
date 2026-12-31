package com.card.learn.module.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.learning.service.IExamPaperService;
import com.card.learn.module.question.converter.QuestionConverter;
import com.card.learn.module.question.mapper.BizExamPaperQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionAttemptMapper;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionMaterialMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.mapper.BizUserQuestionStatMapper;
import com.card.learn.module.question.model.dto.PaperImportFromBankDTO;
import com.card.learn.module.question.model.dto.QuestionAttemptDTO;
import com.card.learn.module.question.model.dto.QuestionCardRelDTO;
import com.card.learn.module.question.model.dto.QuestionImportDTO;
import com.card.learn.module.question.model.dto.QuestionMaterialSaveDTO;
import com.card.learn.module.question.model.dto.QuestionOptionDTO;
import com.card.learn.module.question.model.dto.QuestionQueryDTO;
import com.card.learn.module.question.model.dto.QuestionRelAuditBatchDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.dto.QuestionSourceSaveDTO;
import com.card.learn.module.question.model.dto.QuestionStatUpdateDTO;
import com.card.learn.module.question.model.entity.BizExamPaperQuestion;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionAttempt;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.entity.BizQuestionMaterial;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import com.card.learn.module.question.model.entity.BizUserQuestionStat;
import com.card.learn.module.question.model.vo.CardExamMetaVO;
import com.card.learn.module.question.model.vo.CardQuestionSummaryVO;
import com.card.learn.module.question.model.vo.QuestionAttemptResultVO;
import com.card.learn.module.question.model.vo.QuestionBankStatsVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionImportPreviewVO;
import com.card.learn.module.question.model.vo.QuestionMaterialVO;
import com.card.learn.module.question.model.vo.QuestionMistakeStatsVO;
import com.card.learn.module.question.model.vo.QuestionSourceVO;
import com.card.learn.module.question.model.vo.QuestionUserStatVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import com.card.learn.module.question.service.IQuestionBankService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 统一题库、题源与双向题卡关联核心服务实现（v7.2）
 * <p>严格遵守模块化边界：跨模块仅通过 Service 读取卡片、科目与用户掌握进度。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionBankServiceImpl implements IQuestionBankService {

    private static final Set<String> VALID_SOURCE_TYPES = new HashSet<String>(Arrays.asList(
            "UNIFIED_EXAM", "SCHOOL_EXAM", "TEXTBOOK", "WORKBOOK", "MOCK_PAPER", "AI_VARIANT", "USER_CUSTOM"
    ));
    private static final Set<String> REAL_EXAM_SOURCE_TYPES = new HashSet<String>(Arrays.asList(
            "UNIFIED_EXAM", "SCHOOL_EXAM"
    ));
    private static final Set<String> VALID_QUESTION_TYPES = new HashSet<String>(Arrays.asList(
            "SINGLE", "MULTIPLE", "JUDGE", "FILL_BLANK", "ESSAY", "CODE", "CASE_SUB"
    ));
    private static final Set<String> VALID_RELATION_ROLES = new HashSet<String>(Arrays.asList(
            "PRIMARY", "SECONDARY", "PREREQUISITE", "DISTRACTOR"
    ));
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9_+\\-#]{2,}|[\\u4e00-\\u9fa5]{2,}");
    private static final Set<String> STOP_WORDS = new HashSet<String>(Arrays.asList(
            "什么", "如何", "怎么", "哪些", "以下", "关于", "下列", "说法", "正确", "错误", "不是",
            "主要", "基本", "概念", "区别", "特点", "原理", "作用", "过程", "方法", "常见", "包括",
            "问题", "题目", "选项", "解析", "答案", "进行", "可以", "一个", "以及", "其中", "如果"
    ));

    private final BizQuestionSourceMapper sourceMapper;
    private final BizQuestionMaterialMapper materialMapper;
    private final BizQuestionMapper questionMapper;
    private final BizQuestionCardRelMapper cardRelMapper;
    private final BizQuestionAttemptMapper attemptMapper;
    private final BizUserQuestionStatMapper userStatMapper;
    private final BizExamPaperQuestionMapper paperQuestionMapper;
    private final QuestionConverter questionConverter;
    private final IBizCardService cardService;
    private final IBizSubjectService subjectService;
    private final IBizUserProgressService userProgressService;
    private final IExamPaperService examPaperService;
    private final ObjectMapper objectMapper;

    // ================= 题源管理 =================

    @Override
    public List<QuestionSourceVO> listSources(Long subjectId, String sourceType, String keyword, boolean onlyEnabled) {
        LambdaQueryWrapper<BizQuestionSource> qw = new LambdaQueryWrapper<BizQuestionSource>();
        if (subjectId != null) {
            qw.and(w -> w.eq(BizQuestionSource::getSubjectId, subjectId)
                    .or().isNull(BizQuestionSource::getSubjectId)
                    .or().eq(BizQuestionSource::getSubjectId, 0L));
        }
        if (StringUtils.hasText(sourceType)) {
            qw.eq(BizQuestionSource::getSourceType, sourceType.trim().toUpperCase(Locale.ROOT));
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(BizQuestionSource::getSourceName, kw)
                    .or().like(BizQuestionSource::getOrganization, kw)
                    .or().like(BizQuestionSource::getEditionOrRegion, kw));
        }
        if (onlyEnabled) {
            qw.eq(BizQuestionSource::getStatus, "0");
        }
        qw.orderByDesc(BizQuestionSource::getAuthorityLevel)
                .orderByDesc(BizQuestionSource::getExamYear)
                .orderByDesc(BizQuestionSource::getSourceId);

        List<BizQuestionSource> entities = sourceMapper.selectList(qw);
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, Integer> countMap = loadSourceQuestionCounts();
        Map<Long, String> subjectNameMap = loadSubjectNameMap();
        List<QuestionSourceVO> result = new ArrayList<QuestionSourceVO>(entities.size());
        for (BizQuestionSource entity : entities) {
            QuestionSourceVO vo = questionConverter.toSourceVO(entity);
            vo.setQuestionCount(countMap.getOrDefault(entity.getSourceId(), 0));
            if (entity.getSubjectId() != null) {
                vo.setSubjectName(subjectNameMap.get(entity.getSubjectId()));
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionSourceVO createSource(Long userId, QuestionSourceSaveDTO dto) {
        validateSourceDTO(dto);
        BizQuestionSource entity = new BizQuestionSource();
        applySourceFields(entity, dto);
        entity.setCreateBy(userId);
        entity.setDelFlag("0");
        sourceMapper.insert(entity);
        return buildSourceVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionSourceVO updateSource(Long sourceId, QuestionSourceSaveDTO dto) {
        BizQuestionSource existing = sourceMapper.selectById(sourceId);
        if (existing == null) {
            throw new BusinessException("题目来源不存在");
        }
        validateSourceDTO(dto);
        applySourceFields(existing, dto);
        sourceMapper.updateById(existing);
        return buildSourceVO(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSource(Long sourceId) {
        BizQuestionSource existing = sourceMapper.selectById(sourceId);
        if (existing == null) {
            throw new BusinessException("题目来源不存在");
        }
        Long refCount = questionMapper.selectCount(new LambdaQueryWrapper<BizQuestion>()
                .eq(BizQuestion::getSourceId, sourceId));
        if (refCount != null && refCount > 0) {
            throw new BusinessException("该题源下仍关联 " + refCount + " 道题目，请先迁移或解绑后再删除");
        }
        sourceMapper.deleteById(sourceId);
    }

    // ================= 共享材料/案例管理 =================

    @Override
    public List<QuestionMaterialVO> listMaterials(Long subjectId, Long sourceId) {
        LambdaQueryWrapper<BizQuestionMaterial> qw = new LambdaQueryWrapper<BizQuestionMaterial>();
        if (subjectId != null) {
            qw.eq(BizQuestionMaterial::getSubjectId, subjectId);
        }
        if (sourceId != null) {
            qw.eq(BizQuestionMaterial::getSourceId, sourceId);
        }
        qw.orderByDesc(BizQuestionMaterial::getMaterialId);
        List<BizQuestionMaterial> list = materialMapper.selectList(qw);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, String> subjectMap = loadSubjectNameMap();
        Map<Long, BizQuestionSource> sourceMap = loadSourcesByIds(extractMaterialSourceIds(list));
        Map<Long, Integer> materialCounts = loadMaterialQuestionCounts();
        List<QuestionMaterialVO> result = new ArrayList<QuestionMaterialVO>(list.size());
        for (BizQuestionMaterial item : list) {
            QuestionMaterialVO vo = questionConverter.toMaterialVO(item);
            if (item.getSubjectId() != null) {
                vo.setSubjectName(subjectMap.get(item.getSubjectId()));
            }
            if (item.getSourceId() != null && sourceMap.containsKey(item.getSourceId())) {
                vo.setSourceName(sourceMap.get(item.getSourceId()).getSourceName());
            }
            vo.setQuestionCount(materialCounts.getOrDefault(item.getMaterialId(), 0));
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionMaterialVO createMaterial(Long userId, QuestionMaterialSaveDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getTitle()) || !StringUtils.hasText(dto.getMaterialContent())) {
            throw new BusinessException("材料标题与正文不能为空");
        }
        BizQuestionMaterial entity = new BizQuestionMaterial();
        entity.setSubjectId(dto.getSubjectId());
        entity.setSourceId(dto.getSourceId());
        entity.setTitle(dto.getTitle().trim());
        entity.setMaterialType(StringUtils.hasText(dto.getMaterialType())
                ? dto.getMaterialType().trim().toUpperCase(Locale.ROOT) : "CLINICAL_CASE");
        entity.setMaterialContent(dto.getMaterialContent().trim());
        entity.setCreateBy(userId);
        entity.setDelFlag("0");
        materialMapper.insert(entity);
        return questionConverter.toMaterialVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionMaterialVO updateMaterial(Long materialId, QuestionMaterialSaveDTO dto) {
        BizQuestionMaterial entity = materialMapper.selectById(materialId);
        if (entity == null) {
            throw new BusinessException("共享材料不存在");
        }
        if (dto == null || !StringUtils.hasText(dto.getTitle()) || !StringUtils.hasText(dto.getMaterialContent())) {
            throw new BusinessException("材料标题与正文不能为空");
        }
        entity.setSubjectId(dto.getSubjectId());
        entity.setSourceId(dto.getSourceId());
        entity.setTitle(dto.getTitle().trim());
        if (StringUtils.hasText(dto.getMaterialType())) {
            entity.setMaterialType(dto.getMaterialType().trim().toUpperCase(Locale.ROOT));
        }
        entity.setMaterialContent(dto.getMaterialContent().trim());
        materialMapper.updateById(entity);
        return questionConverter.toMaterialVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMaterial(Long materialId) {
        BizQuestionMaterial entity = materialMapper.selectById(materialId);
        if (entity == null) {
            throw new BusinessException("共享材料不存在");
        }
        materialMapper.deleteById(materialId);
    }

    // ================= 题目 CRUD 与检索 =================

    @Override
    public Page<QuestionVO> pageAdminQuestions(QuestionQueryDTO query) {
        QuestionQueryDTO safe = normalizeQuery(query, false);
        Page<BizQuestion> mpPage = new Page<BizQuestion>(safe.getPageNum(), safe.getPageSize());
        IPage<BizQuestion> rawPage = questionMapper.selectQuestionPage(mpPage, safe, null);
        return toQuestionVOPage(rawPage, null, true);
    }

    @Override
    public Page<QuestionVO> pageLearnerQuestions(QuestionQueryDTO query, Long userId) {
        QuestionQueryDTO safe = normalizeQuery(query, true);
        Page<BizQuestion> mpPage = new Page<BizQuestion>(safe.getPageNum(), safe.getPageSize());
        IPage<BizQuestion> rawPage = questionMapper.selectQuestionPage(mpPage, safe, userId);
        return toQuestionVOPage(rawPage, userId, false);
    }

    @Override
    public QuestionVO getQuestionDetail(Long questionId, Long userId, boolean includePendingLinks) {
        BizQuestion entity = questionMapper.selectById(questionId);
        if (entity == null) {
            throw new BusinessException("题目不存在");
        }
        List<QuestionVO> hydrated = hydrateQuestions(Collections.singletonList(entity), userId, includePendingLinks);
        return hydrated.get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionVO createQuestion(Long userId, QuestionSaveDTO dto) {
        validateQuestionDTO(dto);
        String optionsJson = resolveOptionsJson(dto);
        String contentHash = computeContentHash(dto.getSubjectId(), dto.getStem(), optionsJson);
        ensureNoDuplicateHash(dto.getSubjectId(), contentHash, null);

        BizQuestion entity = new BizQuestion();
        applyQuestionFields(entity, dto, optionsJson, contentHash);
        entity.setAttemptCount(0);
        entity.setCorrectCount(0);
        entity.setAccuracyRate(BigDecimal.ZERO);
        entity.setCreateBy(userId);
        entity.setDelFlag("0");
        questionMapper.insert(entity);

        if (dto.getCardLinks() != null) {
            replaceQuestionCardLinks(entity.getQuestionId(), userId, dto.getCardLinks());
        }
        return getQuestionDetail(entity.getQuestionId(), userId, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionVO updateQuestion(Long questionId, Long userId, QuestionSaveDTO dto) {
        BizQuestion entity = questionMapper.selectById(questionId);
        if (entity == null) {
            throw new BusinessException("题目不存在");
        }
        validateQuestionDTO(dto);
        String optionsJson = resolveOptionsJson(dto);
        String contentHash = computeContentHash(dto.getSubjectId(), dto.getStem(), optionsJson);
        ensureNoDuplicateHash(dto.getSubjectId(), contentHash, questionId);

        applyQuestionFields(entity, dto, optionsJson, contentHash);
        questionMapper.updateById(entity);

        if (dto.getCardLinks() != null) {
            replaceQuestionCardLinks(questionId, userId, dto.getCardLinks());
        }
        return getQuestionDetail(questionId, userId, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteQuestion(Long questionId) {
        BizQuestion entity = questionMapper.selectById(questionId);
        if (entity == null) {
            throw new BusinessException("题目不存在");
        }
        questionMapper.deleteById(questionId);
    }

    // ================= 双向题卡语义关联 =================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionCardLinkVO upsertCardRelation(Long questionId, Long userId, QuestionCardRelDTO dto) {
        if (questionMapper.selectById(questionId) == null) {
            throw new BusinessException("题目不存在");
        }
        if (dto == null || dto.getCardId() == null) {
            throw new BusinessException("请选择要关联的知识卡片");
        }
        BizCard card = cardService.getById(dto.getCardId());
        if (card == null) {
            throw new BusinessException("关联的知识卡片不存在");
        }
        String role = normalizeRole(dto.getRelationRole());
        String optionKey = normalizeOptionKey(dto.getOptionKey());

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

        List<QuestionCardLinkVO> vos = hydrateCardLinks(Collections.singletonList(rel), userId, false);
        return vos.get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCardRelation(Long relId) {
        if (cardRelMapper.selectById(relId) == null) {
            throw new BusinessException("题卡关联记录不存在");
        }
        cardRelMapper.deleteById(relId);
    }

    @Override
    public Page<QuestionCardLinkVO> pagePendingRelations(Integer pageNum, Integer pageSize) {
        int safePage = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int safeSize = (pageSize == null || pageSize < 1) ? 15 : Math.min(pageSize, 100);
        Page<BizQuestionCardRel> mpPage = new Page<BizQuestionCardRel>(safePage, safeSize);
        IPage<BizQuestionCardRel> raw = cardRelMapper.selectPage(mpPage,
                new LambdaQueryWrapper<BizQuestionCardRel>()
                        .eq(BizQuestionCardRel::getAuditStatus, "PENDING")
                        .orderByDesc(BizQuestionCardRel::getWeight)
                        .orderByDesc(BizQuestionCardRel::getRelId));

        Page<QuestionCardLinkVO> result = new Page<QuestionCardLinkVO>(raw.getCurrent(), raw.getSize(), raw.getTotal());
        result.setRecords(hydrateCardLinks(raw.getRecords(), null, true));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchAuditRelations(QuestionRelAuditBatchDTO dto) {
        if (dto == null || dto.getRelIds() == null || dto.getRelIds().isEmpty()) {
            throw new BusinessException("请至少选择一条待审核关联记录");
        }
        String status = dto.getAuditStatus() == null ? "" : dto.getAuditStatus().trim().toUpperCase(Locale.ROOT);
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new BusinessException("审核状态仅支持 APPROVED 或 REJECTED");
        }
        int updated = 0;
        for (Long relId : dto.getRelIds()) {
            BizQuestionCardRel rel = cardRelMapper.selectById(relId);
            if (rel != null) {
                rel.setAuditStatus(status);
                cardRelMapper.updateById(rel);
                updated++;
            }
        }
        return updated;
    }

    @Override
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
        Set<String> questionTokens = extractTokens(combinedQuestionText);

        // 查询当前科目下的有效卡片（通过 IBizCardService 严守模块边界）
        LambdaQueryWrapper<BizCard> cardQw = new LambdaQueryWrapper<BizCard>();
        if (question.getSubjectId() != null) {
            cardQw.eq(BizCard::getSubjectId, question.getSubjectId());
        }
        cardQw.and(w -> w.isNull(BizCard::getAuditStatus).or().eq(BizCard::getAuditStatus, "1"));
        List<BizCard> candidates = cardService.list(cardQw);
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        // 排除已经关联的卡片
        List<BizQuestionCardRel> existingRels = cardRelMapper.selectList(
                new LambdaQueryWrapper<BizQuestionCardRel>().eq(BizQuestionCardRel::getQuestionId, questionId));
        Set<Long> linkedCardIds = new HashSet<Long>();
        for (BizQuestionCardRel rel : existingRels) {
            linkedCardIds.add(rel.getCardId());
        }

        List<ScoredCardCandidate> scored = new ArrayList<ScoredCardCandidate>();
        for (BizCard card : candidates) {
            if (linkedCardIds.contains(card.getCardId())) {
                continue;
            }
            ScoredCardCandidate sc = scoreCardMatch(card, combinedQuestionText, questionTokens);
            if (sc != null && sc.score > 0.08) {
                scored.add(sc);
            }
        }

        Collections.sort(scored, new Comparator<ScoredCardCandidate>() {
            @Override
            public int compare(ScoredCardCandidate a, ScoredCardCandidate b) {
                return Double.compare(b.score, a.score);
            }
        });

        Map<Long, String> subjectMap = loadSubjectNameMap();
        List<QuestionCardLinkVO> suggestions = new ArrayList<QuestionCardLinkVO>();
        int count = Math.min(safeLimit, scored.size());
        for (int i = 0; i < count; i++) {
            ScoredCardCandidate item = scored.get(i);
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

    @Override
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

    // ================= 学习端闭环 =================

    @Override
    public CardQuestionSummaryVO getCardQuestions(Long cardId, Long userId) {
        List<BizQuestion> rawList = questionMapper.selectQuestionsByCardId(cardId);
        // 按 questionId 去重保留顺序（避免同一题与同卡建多条角色记录导致重复）
        Map<Long, BizQuestion> dedup = new LinkedHashMap<Long, BizQuestion>();
        if (rawList != null) {
            for (BizQuestion q : rawList) {
                if (!dedup.containsKey(q.getQuestionId())) {
                    dedup.put(q.getQuestionId(), q);
                }
            }
        }
        List<BizQuestion> uniqueList = new ArrayList<BizQuestion>(dedup.values());
        List<QuestionVO> questions = hydrateQuestions(uniqueList, userId, false);

        int realExamCount = 0;
        TreeSet<Integer> yearSet = new TreeSet<Integer>(Collections.reverseOrder());
        int attemptedCount = 0;
        int wrongCount = 0;
        for (QuestionVO vo : questions) {
            if (vo.getSourceType() != null && REAL_EXAM_SOURCE_TYPES.contains(vo.getSourceType())) {
                realExamCount++;
                if (vo.getSourceYear() != null) {
                    yearSet.add(vo.getSourceYear());
                }
            }
            if (vo.getUserStat() != null && vo.getUserStat().getAttemptCount() != null
                    && vo.getUserStat().getAttemptCount() > 0) {
                attemptedCount++;
                if (Integer.valueOf(0).equals(vo.getUserStat().getLastIsCorrect())) {
                    wrongCount++;
                }
            }
        }

        CardQuestionSummaryVO summary = new CardQuestionSummaryVO();
        summary.setCardId(cardId);
        summary.setTotalCount(questions.size());
        summary.setRealExamCount(realExamCount);
        summary.setExamYears(new ArrayList<Integer>(yearSet));
        summary.setAttemptedCount(attemptedCount);
        summary.setWrongCount(wrongCount);
        summary.setQuestions(questions);
        return summary;
    }

    @Override
    public List<QuestionCardLinkVO> getQuestionLinkedCards(Long questionId, Long userId) {
        if (questionMapper.selectById(questionId) == null) {
            throw new BusinessException("题目不存在");
        }
        List<BizQuestionCardRel> rels = cardRelMapper.selectByQuestionIds(Collections.singletonList(questionId), true);
        return hydrateCardLinks(rels, userId, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionAttemptResultVO submitAttempt(Long questionId, Long userId, QuestionAttemptDTO dto) {
        if (userId == null) {
            throw new BusinessException("请先登录后再提交作答");
        }
        BizQuestion question = questionMapper.selectById(questionId);
        if (question == null) {
            throw new BusinessException("题目不存在");
        }
        if (dto == null) {
            throw new BusinessException("作答参数不能为空");
        }

        boolean autoGraded = isObjectiveType(question.getQuestionType());
        int isCorrect;
        if (autoGraded) {
            if (!StringUtils.hasText(dto.getUserAnswer())) {
                throw new BusinessException("请选择或填写你的答案");
            }
            isCorrect = gradeAnswer(question.getQuestionType(), question.getAnswer(), dto.getUserAnswer()) ? 1 : 0;
        } else {
            isCorrect = (dto.getSelfEvalCorrect() != null && dto.getSelfEvalCorrect() == 1) ? 1 : 0;
        }

        LocalDateTime now = LocalDateTime.now();

        // 1. 写入单题作答流水
        BizQuestionAttempt attempt = new BizQuestionAttempt();
        attempt.setUserId(userId);
        attempt.setQuestionId(questionId);
        attempt.setSourceCardId(dto.getSourceCardId());
        attempt.setPracticeScene(StringUtils.hasText(dto.getPracticeScene())
                ? dto.getPracticeScene().trim().toUpperCase(Locale.ROOT) : "BANK_DRILL");
        attempt.setUserAnswer(dto.getUserAnswer() != null ? dto.getUserAnswer().trim() : "");
        attempt.setIsCorrect(isCorrect);
        attempt.setSpentSeconds(dto.getSpentSeconds() != null && dto.getSpentSeconds() >= 0 ? dto.getSpentSeconds() : 0);
        attempt.setMistakeReasonTag(StringUtils.hasText(dto.getMistakeReasonTag())
                ? dto.getMistakeReasonTag().trim().toUpperCase(Locale.ROOT) : null);
        attemptMapper.insert(attempt);

        // 2. 更新题目全站作答统计
        int totalAttempts = (question.getAttemptCount() == null ? 0 : question.getAttemptCount()) + 1;
        int totalCorrect = (question.getCorrectCount() == null ? 0 : question.getCorrectCount()) + isCorrect;
        BigDecimal accuracy = BigDecimal.valueOf(totalCorrect)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalAttempts), 2, RoundingMode.HALF_UP);
        question.setAttemptCount(totalAttempts);
        question.setCorrectCount(totalCorrect);
        question.setAccuracyRate(accuracy);
        questionMapper.updateById(question);

        // 3. 更新用户单题聚合统计
        BizUserQuestionStat stat = userStatMapper.selectOne(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .eq(BizUserQuestionStat::getQuestionId, questionId)
                .last("LIMIT 1"));
        if (stat == null) {
            stat = new BizUserQuestionStat();
            stat.setUserId(userId);
            stat.setQuestionId(questionId);
            stat.setAttemptCount(1);
            stat.setCorrectCount(isCorrect);
            stat.setWrongCount(isCorrect == 1 ? 0 : 1);
            stat.setFavorited(0);
            stat.setLastIsCorrect(isCorrect);
            stat.setLastUserAnswer(attempt.getUserAnswer());
            stat.setLastMistakeReason(attempt.getMistakeReasonTag());
            stat.setLastAttemptAt(now);
            if (isCorrect == 0) {
                stat.setNextRetryAt(now.plusDays(1));
            }
            userStatMapper.insert(stat);
        } else {
            stat.setAttemptCount((stat.getAttemptCount() == null ? 0 : stat.getAttemptCount()) + 1);
            stat.setCorrectCount((stat.getCorrectCount() == null ? 0 : stat.getCorrectCount()) + isCorrect);
            stat.setWrongCount((stat.getWrongCount() == null ? 0 : stat.getWrongCount()) + (isCorrect == 1 ? 0 : 1));
            stat.setLastIsCorrect(isCorrect);
            stat.setLastUserAnswer(attempt.getUserAnswer());
            if (attempt.getMistakeReasonTag() != null) {
                stat.setLastMistakeReason(attempt.getMistakeReasonTag());
            }
            stat.setLastAttemptAt(now);
            stat.setNextRetryAt(isCorrect == 0 ? now.plusDays(1) : null);
            userStatMapper.updateById(stat);
        }

        // 4. 加载关联卡片与「假会预警」检测
        List<QuestionCardLinkVO> linkedCards = getQuestionLinkedCards(questionId, userId);
        List<Long> fakeMasteryCardIds = new ArrayList<Long>();
        List<String> fakeMasteryCardTitles = new ArrayList<String>();
        if (isCorrect == 0 && !linkedCards.isEmpty()) {
            for (QuestionCardLinkVO link : linkedCards) {
                if (Integer.valueOf(2).equals(link.getUserMasteryStatus())) {
                    if (!fakeMasteryCardIds.contains(link.getCardId())) {
                        fakeMasteryCardIds.add(link.getCardId());
                        fakeMasteryCardTitles.add(link.getCardFront());
                    }
                }
            }
        }

        QuestionAttemptResultVO result = new QuestionAttemptResultVO();
        result.setAttemptId(attempt.getAttemptId());
        result.setQuestionId(questionId);
        result.setIsCorrect(isCorrect);
        result.setAutoGraded(autoGraded);
        result.setUserAnswer(attempt.getUserAnswer());
        result.setCorrectAnswer(question.getAnswer());
        result.setAnalysis(question.getAnalysis());
        result.setMistakeReasonTag(attempt.getMistakeReasonTag());
        result.setFakeMasteryWarning(!fakeMasteryCardIds.isEmpty());
        result.setFakeMasteryCardIds(fakeMasteryCardIds);
        result.setFakeMasteryCardTitles(fakeMasteryCardTitles);
        result.setLinkedCards(linkedCards);
        result.setUserStat(questionConverter.toUserStatVO(stat));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionUserStatVO updateUserQuestionStat(Long questionId, Long userId, QuestionStatUpdateDTO dto) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        if (questionMapper.selectById(questionId) == null) {
            throw new BusinessException("题目不存在");
        }
        if (dto == null) {
            throw new BusinessException("更新参数不能为空");
        }
        BizUserQuestionStat stat = userStatMapper.selectOne(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .eq(BizUserQuestionStat::getQuestionId, questionId)
                .last("LIMIT 1"));
        if (stat == null) {
            stat = new BizUserQuestionStat();
            stat.setUserId(userId);
            stat.setQuestionId(questionId);
            stat.setAttemptCount(0);
            stat.setCorrectCount(0);
            stat.setWrongCount(0);
            stat.setFavorited(dto.getFavorited() != null && dto.getFavorited() == 1 ? 1 : 0);
            stat.setPersonalNote(dto.getPersonalNote());
            stat.setLastMistakeReason(dto.getLastMistakeReason());
            userStatMapper.insert(stat);
        } else {
            if (dto.getFavorited() != null) {
                stat.setFavorited(dto.getFavorited() == 1 ? 1 : 0);
            }
            if (dto.getPersonalNote() != null) {
                stat.setPersonalNote(dto.getPersonalNote().trim());
            }
            if (dto.getLastMistakeReason() != null) {
                stat.setLastMistakeReason(dto.getLastMistakeReason().trim().toUpperCase(Locale.ROOT));
            }
            userStatMapper.updateById(stat);
        }
        return questionConverter.toUserStatVO(stat);
    }

    @Override
    public QuestionBankStatsVO getBankStats(Long userId) {
        Long totalQuestions = questionMapper.selectCount(new LambdaQueryWrapper<BizQuestion>());
        Long totalSources = sourceMapper.selectCount(new LambdaQueryWrapper<BizQuestionSource>());
        Long linkedQuestions = questionMapper.countLinkedQuestions();
        Long pendingRelCount = cardRelMapper.selectCount(new LambdaQueryWrapper<BizQuestionCardRel>()
                .eq(BizQuestionCardRel::getAuditStatus, "PENDING"));
        Long realExamQuestions = sourceMapper.countRealExamQuestions(null);

        long totalQ = totalQuestions == null ? 0L : totalQuestions;
        long linkedQ = linkedQuestions == null ? 0L : linkedQuestions;

        QuestionBankStatsVO vo = new QuestionBankStatsVO();
        vo.setTotalQuestions(totalQ);
        vo.setTotalSources(totalSources == null ? 0L : totalSources);
        vo.setLinkedQuestions(linkedQ);
        vo.setUnlinkedQuestions(Math.max(0L, totalQ - linkedQ));
        vo.setPendingRelCount(pendingRelCount == null ? 0L : pendingRelCount);
        vo.setRealExamQuestions(realExamQuestions == null ? 0L : realExamQuestions);

        if (userId != null) {
            Long attempted = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                    .eq(BizUserQuestionStat::getUserId, userId)
                    .gt(BizUserQuestionStat::getAttemptCount, 0));
            Long wrong = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                    .eq(BizUserQuestionStat::getUserId, userId)
                    .eq(BizUserQuestionStat::getLastIsCorrect, 0));
            Long fav = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                    .eq(BizUserQuestionStat::getUserId, userId)
                    .eq(BizUserQuestionStat::getFavorited, 1));
            vo.setUserAttemptedCount(attempted == null ? 0L : attempted);
            vo.setUserWrongCount(wrong == null ? 0L : wrong);
            vo.setUserFavoritedCount(fav == null ? 0L : fav);
        } else {
            vo.setUserAttemptedCount(0L);
            vo.setUserWrongCount(0L);
            vo.setUserFavoritedCount(0L);
        }
        return vo;
    }

    // ================= v7.3 增强扩展实现 =================

    @Override
    public Map<Long, CardExamMetaVO> getCardExamMetaMap(List<Long> cardIds) {
        if (cardIds == null || cardIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = questionMapper.selectCardExamMetaRows(cardIds);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Set<Long>> cardTotalQs = new HashMap<Long, Set<Long>>();
        Map<Long, Set<Long>> cardRealExamQs = new HashMap<Long, Set<Long>>();
        Map<Long, TreeSet<Integer>> cardYears = new HashMap<Long, TreeSet<Integer>>();

        for (Map<String, Object> row : rows) {
            Object cidObj = row.get("cardId");
            Object qidObj = row.get("questionId");
            if (cidObj == null || qidObj == null) {
                continue;
            }
            Long cid = Long.valueOf(cidObj.toString());
            Long qid = Long.valueOf(qidObj.toString());
            String sourceType = row.get("sourceType") == null ? null : row.get("sourceType").toString();
            Integer examYear = row.get("examYear") == null ? null : Integer.valueOf(row.get("examYear").toString());

            Set<Long> totalSet = cardTotalQs.get(cid);
            if (totalSet == null) {
                totalSet = new HashSet<Long>();
                cardTotalQs.put(cid, totalSet);
            }
            totalSet.add(qid);

            if (sourceType != null && REAL_EXAM_SOURCE_TYPES.contains(sourceType)) {
                Set<Long> examSet = cardRealExamQs.get(cid);
                if (examSet == null) {
                    examSet = new HashSet<Long>();
                    cardRealExamQs.put(cid, examSet);
                }
                examSet.add(qid);
                if (examYear != null) {
                    TreeSet<Integer> years = cardYears.get(cid);
                    if (years == null) {
                        years = new TreeSet<Integer>(Collections.reverseOrder());
                        cardYears.put(cid, years);
                    }
                    years.add(examYear);
                }
            }
        }

        Map<Long, CardExamMetaVO> result = new HashMap<Long, CardExamMetaVO>();
        for (Map.Entry<Long, Set<Long>> entry : cardTotalQs.entrySet()) {
            Long cid = entry.getKey();
            CardExamMetaVO meta = new CardExamMetaVO();
            meta.setCardId(cid);
            meta.setTotalCount(entry.getValue().size());
            Set<Long> realSet = cardRealExamQs.get(cid);
            meta.setRealExamCount(realSet == null ? 0 : realSet.size());
            TreeSet<Integer> years = cardYears.get(cid);
            if (years != null && !years.isEmpty()) {
                meta.setExamYears(new ArrayList<Integer>(years));
                meta.setLatestExamYear(years.first());
            } else {
                meta.setExamYears(Collections.<Integer>emptyList());
            }
            result.put(cid, meta);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void demoteCardForReview(Long cardId, Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        if (cardId == null || cardService.getById(cardId) == null) {
            throw new BusinessException("知识卡片不存在");
        }
        BizUserProgress existing = userProgressService.getByUserIdAndCardId(userId, cardId);
        BizUserProgress progress = existing != null ? existing : new BizUserProgress();
        progress.setUserId(userId);
        progress.setCardId(cardId);
        progress.setStatus(0);
        progress.setLastQuality(1);
        progress.setFailStreak((existing != null && existing.getFailStreak() != null ? existing.getFailStreak() : 0) + 1);
        progress.setNextReviewTime(LocalDateTime.now());
        progress.setIntervalDays(1);
        userProgressService.updateProgress(progress);
    }

    @Override
    public List<QuestionVO> getRelatedQuestions(Long questionId, Long userId, int limit) {
        BizQuestion current = questionMapper.selectById(questionId);
        if (current == null) {
            throw new BusinessException("题目不存在");
        }
        int safeLimit = limit <= 0 ? 5 : Math.min(limit, 15);
        LinkedHashMap<Long, BizQuestion> collected = new LinkedHashMap<Long, BizQuestion>();

        // 1. 优先同母题/变式家族
        Long familyRootId = current.getParentQuestionId() != null ? current.getParentQuestionId() : current.getQuestionId();
        List<BizQuestion> family = questionMapper.selectList(new LambdaQueryWrapper<BizQuestion>()
                .eq(BizQuestion::getStatus, "0")
                .and(w -> w.eq(BizQuestion::getParentQuestionId, familyRootId)
                        .or().eq(BizQuestion::getQuestionId, familyRootId))
                .ne(BizQuestion::getQuestionId, questionId)
                .last("LIMIT " + safeLimit));
        if (family != null) {
            for (BizQuestion q : family) {
                collected.put(q.getQuestionId(), q);
            }
        }

        // 2. 不足时补充共享同一核心知识卡片的题目
        if (collected.size() < safeLimit) {
            List<BizQuestionCardRel> myRels = cardRelMapper.selectByQuestionIds(Collections.singletonList(questionId), true);
            Set<Long> primaryCardIds = new LinkedHashSet<Long>();
            for (BizQuestionCardRel r : myRels) {
                if ("PRIMARY".equals(r.getRelationRole())) {
                    primaryCardIds.add(r.getCardId());
                }
            }
            if (primaryCardIds.isEmpty()) {
                for (BizQuestionCardRel r : myRels) {
                    primaryCardIds.add(r.getCardId());
                }
            }
            for (Long cid : primaryCardIds) {
                if (collected.size() >= safeLimit) {
                    break;
                }
                List<BizQuestion> sameCardQs = questionMapper.selectQuestionsByCardId(cid);
                if (sameCardQs != null) {
                    for (BizQuestion q : sameCardQs) {
                        if (!q.getQuestionId().equals(questionId) && !collected.containsKey(q.getQuestionId())) {
                            collected.put(q.getQuestionId(), q);
                            if (collected.size() >= safeLimit) {
                                break;
                            }
                        }
                    }
                }
            }
        }

        return hydrateQuestions(new ArrayList<BizQuestion>(collected.values()), userId, false);
    }

    @Override
    public QuestionMistakeStatsVO getMistakeStats(Long userId) {
        QuestionMistakeStatsVO vo = new QuestionMistakeStatsVO();
        vo.setTotalWrong(0);
        vo.setByReason(Collections.<QuestionMistakeStatsVO.MistakeBucketVO>emptyList());
        vo.setBySubject(Collections.<QuestionMistakeStatsVO.MistakeBucketVO>emptyList());
        if (userId == null) {
            return vo;
        }
        List<BizUserQuestionStat> wrongStats = userStatMapper.selectList(
                new LambdaQueryWrapper<BizUserQuestionStat>()
                        .eq(BizUserQuestionStat::getUserId, userId)
                        .eq(BizUserQuestionStat::getLastIsCorrect, 0));
        if (wrongStats == null || wrongStats.isEmpty()) {
            return vo;
        }
        vo.setTotalWrong(wrongStats.size());

        Map<String, String> reasonLabels = new LinkedHashMap<String, String>();
        reasonLabels.put("CONCEPT_BLUR", "概念模糊");
        reasonLabels.put("TRAP_OPTION", "误入干扰项");
        reasonLabels.put("CALC_ERROR", "计算/推导失误");
        reasonLabels.put("FORGOT", "公式/细节遗忘");
        reasonLabels.put("CARELESS", "审题粗心");
        reasonLabels.put("UNCLASSIFIED", "未归类错因");

        Map<String, Integer> reasonCounts = new LinkedHashMap<String, Integer>();
        for (String key : reasonLabels.keySet()) {
            reasonCounts.put(key, 0);
        }

        Set<Long> qIds = new HashSet<Long>();
        for (BizUserQuestionStat s : wrongStats) {
            qIds.add(s.getQuestionId());
            String r = StringUtils.hasText(s.getLastMistakeReason())
                    ? s.getLastMistakeReason().trim().toUpperCase(Locale.ROOT) : "UNCLASSIFIED";
            if (!reasonCounts.containsKey(r)) {
                r = "UNCLASSIFIED";
            }
            reasonCounts.put(r, reasonCounts.get(r) + 1);
        }

        List<QuestionMistakeStatsVO.MistakeBucketVO> byReason = new ArrayList<QuestionMistakeStatsVO.MistakeBucketVO>();
        for (Map.Entry<String, Integer> entry : reasonCounts.entrySet()) {
            if (entry.getValue() > 0) {
                QuestionMistakeStatsVO.MistakeBucketVO b = new QuestionMistakeStatsVO.MistakeBucketVO();
                b.setKey(entry.getKey());
                b.setLabel(reasonLabels.get(entry.getKey()));
                b.setCount(entry.getValue());
                byReason.add(b);
            }
        }
        vo.setByReason(byReason);

        Map<Long, String> subjectMap = loadSubjectNameMap();
        List<BizQuestion> questions = questionMapper.selectBatchIds(qIds);
        Map<Long, Integer> subjectCounts = new HashMap<Long, Integer>();
        if (questions != null) {
            for (BizQuestion q : questions) {
                if (q.getSubjectId() != null) {
                    subjectCounts.put(q.getSubjectId(), subjectCounts.getOrDefault(q.getSubjectId(), 0) + 1);
                }
            }
        }
        List<QuestionMistakeStatsVO.MistakeBucketVO> bySubject = new ArrayList<QuestionMistakeStatsVO.MistakeBucketVO>();
        for (Map.Entry<Long, Integer> entry : subjectCounts.entrySet()) {
            QuestionMistakeStatsVO.MistakeBucketVO b = new QuestionMistakeStatsVO.MistakeBucketVO();
            b.setKey(String.valueOf(entry.getKey()));
            b.setLabel(subjectMap.getOrDefault(entry.getKey(), "科目 #" + entry.getKey()));
            b.setCount(entry.getValue());
            bySubject.add(b);
        }
        Collections.sort(bySubject, new Comparator<QuestionMistakeStatsVO.MistakeBucketVO>() {
            @Override
            public int compare(QuestionMistakeStatsVO.MistakeBucketVO a, QuestionMistakeStatsVO.MistakeBucketVO b) {
                return Integer.compare(b.getCount(), a.getCount());
            }
        });
        vo.setBySubject(bySubject);
        return vo;
    }

    @Override
    public QuestionImportPreviewVO previewImport(QuestionImportDTO dto) {
        List<QuestionSaveDTO> parsed = parseImportPayload(dto);
        return evaluateImportItems(parsed);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionImportPreviewVO commitImport(Long userId, QuestionImportDTO dto) {
        List<QuestionSaveDTO> parsed = parseImportPayload(dto);
        QuestionImportPreviewVO preview = evaluateImportItems(parsed);
        int imported = 0;
        int suggested = 0;
        boolean autoSuggest = dto != null && Boolean.TRUE.equals(dto.getAutoSuggestCards());

        for (QuestionImportPreviewVO.ImportItemResult item : preview.getItems()) {
            if (!"READY".equals(item.getStatus()) || item.getQuestion() == null) {
                continue;
            }
            QuestionVO created = createQuestion(userId, item.getQuestion());
            item.setStatus("IMPORTED");
            item.setMessage("导入成功 #" + created.getQuestionId());
            imported++;
            if (autoSuggest && (item.getQuestion().getCardLinks() == null || item.getQuestion().getCardLinks().isEmpty())) {
                List<QuestionCardLinkVO> links = suggestCardLinks(created.getQuestionId(), 2, true, userId);
                suggested += links.size();
            }
        }
        preview.setImportedCount(imported);
        preview.setSuggestedLinksCount(suggested);
        return preview;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Integer> batchSuggestUnlinkedQuestions(Long subjectId, int maxQuestions, Long userId) {
        int safeLimit = maxQuestions <= 0 ? 30 : Math.min(maxQuestions, 100);
        List<Long> unlinkedIds = questionMapper.selectUnlinkedQuestionIds(subjectId, safeLimit);
        int processed = 0;
        int totalSuggestions = 0;
        if (unlinkedIds != null) {
            for (Long qid : unlinkedIds) {
                List<QuestionCardLinkVO> list = suggestCardLinks(qid, 2, true, userId);
                processed++;
                totalSuggestions += list.size();
            }
        }
        Map<String, Integer> result = new HashMap<String, Integer>();
        result.put("processedQuestions", processed);
        result.put("createdSuggestions", totalSuggestions);
        return result;
    }

    @Override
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

        // 查找每题主考卡片作为 relatedCardId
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

    /**
     * 轻量 Markdown 题目批量解析器（支持 --- 分隔块，包级/公开便于单测）
     */
    public static List<QuestionSaveDTO> parseMarkdownQuestions(String raw, Long defaultSubjectId, Long defaultSourceId) {
        if (!StringUtils.hasText(raw)) {
            return Collections.emptyList();
        }
        String[] blocks = raw.split("(?m)^\\s*---\\s*$");
        List<QuestionSaveDTO> list = new ArrayList<QuestionSaveDTO>();
        Pattern optPattern = Pattern.compile("^([A-H])[\\.、:：\\)\\s]+(.+)$");
        for (String block : blocks) {
            String trimmed = block.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            QuestionSaveDTO q = new QuestionSaveDTO();
            q.setSubjectId(defaultSubjectId);
            q.setSourceId(defaultSourceId);
            q.setQuestionType("SINGLE");
            q.setDifficultyLevel(3);

            List<QuestionOptionDTO> options = new ArrayList<QuestionOptionDTO>();
            StringBuilder stemBuf = new StringBuilder();
            StringBuilder analysisBuf = new StringBuilder();
            boolean inAnalysis = false;

            String[] lines = trimmed.split("\\r?\\n");
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.startsWith("题型：") || line.startsWith("题型:")) {
                    String val = line.substring(3).trim().toUpperCase(Locale.ROOT);
                    if (val.contains("多选") || "MULTIPLE".equals(val)) {
                        q.setQuestionType("MULTIPLE");
                    } else if (val.contains("判断") || "JUDGE".equals(val)) {
                        q.setQuestionType("JUDGE");
                    } else if (val.contains("填空") || "FILL_BLANK".equals(val)) {
                        q.setQuestionType("FILL_BLANK");
                    } else if (val.contains("简答") || val.contains("综合") || "ESSAY".equals(val)) {
                        q.setQuestionType("ESSAY");
                    } else {
                        q.setQuestionType("SINGLE");
                    }
                    continue;
                }
                if (line.startsWith("答案：") || line.startsWith("答案:")) {
                    q.setAnswer(line.substring(3).trim());
                    inAnalysis = false;
                    continue;
                }
                if (line.startsWith("出处：") || line.startsWith("出处:")) {
                    q.setSourceDetail(line.substring(3).trim());
                    continue;
                }
                if (line.startsWith("难度：") || line.startsWith("难度:")) {
                    try {
                        q.setDifficultyLevel(Integer.valueOf(line.substring(3).trim()));
                    } catch (Exception ignored) {
                        q.setDifficultyLevel(3);
                    }
                    continue;
                }
                if (line.startsWith("解析：") || line.startsWith("解析:")) {
                    inAnalysis = true;
                    String rest = line.substring(3).trim();
                    if (!rest.isEmpty()) {
                        analysisBuf.append(rest);
                    }
                    continue;
                }
                if (inAnalysis) {
                    if (analysisBuf.length() > 0) {
                        analysisBuf.append('\n');
                    }
                    analysisBuf.append(line);
                    continue;
                }
                Matcher om = optPattern.matcher(line);
                if (om.matches()) {
                    QuestionOptionDTO opt = new QuestionOptionDTO();
                    opt.setKey(om.group(1));
                    opt.setText(om.group(2).trim());
                    options.add(opt);
                    continue;
                }
                String cleanStemLine = line.replaceFirst("^#{1,4}\\s*", "");
                if (stemBuf.length() > 0) {
                    stemBuf.append('\n');
                }
                stemBuf.append(cleanStemLine);
            }
            q.setStem(stemBuf.toString().trim());
            q.setOptions(options);
            q.setAnalysis(analysisBuf.toString().trim());
            if ("SINGLE".equals(q.getQuestionType()) && q.getAnswer() != null && q.getAnswer().contains(",")) {
                q.setQuestionType("MULTIPLE");
            }
            list.add(q);
        }
        return list;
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
            return parseMarkdownQuestions(dto.getRawContent(), dto.getDefaultSubjectId(), dto.getDefaultSourceId());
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
                String optionsJson = resolveOptionsJson(item);
                String hash = computeContentHash(item.getSubjectId(), item.getStem(), optionsJson);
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

    private Map<Long, Integer> loadMaterialQuestionCounts() {
        List<Map<String, Object>> rows = questionMapper.countQuestionsGroupByMaterial();
        Map<Long, Integer> map = new HashMap<Long, Integer>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object mid = row.get("materialId");
                Object cnt = row.get("cnt");
                if (mid != null && cnt != null) {
                    map.put(Long.valueOf(mid.toString()), Integer.valueOf(cnt.toString()));
                }
            }
        }
        return map;
    }

    // ================= 判分与哈希工具（包级可见，方便单测） =================

    public static boolean isObjectiveType(String questionType) {
        if (questionType == null) {
            return false;
        }
        String t = questionType.trim().toUpperCase(Locale.ROOT);
        return "SINGLE".equals(t) || "MULTIPLE".equals(t) || "JUDGE".equals(t) || "FILL_BLANK".equals(t);
    }

    public static boolean gradeAnswer(String questionType, String standardAnswer, String userAnswer) {
        if (!StringUtils.hasText(standardAnswer) || !StringUtils.hasText(userAnswer)) {
            return false;
        }
        String type = questionType == null ? "SINGLE" : questionType.trim().toUpperCase(Locale.ROOT);
        String std = standardAnswer.trim();
        String usr = userAnswer.trim();

        if ("SINGLE".equals(type)) {
            return normalizeSingleLetter(std).equals(normalizeSingleLetter(usr));
        }
        if ("MULTIPLE".equals(type)) {
            return normalizeMultipleLetters(std).equals(normalizeMultipleLetters(usr));
        }
        if ("JUDGE".equals(type)) {
            return normalizeJudge(std).equals(normalizeJudge(usr));
        }
        if ("FILL_BLANK".equals(type)) {
            String normalizedUsr = usr.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            String[] accepted = std.split("\\|\\|");
            for (String candidate : accepted) {
                if (candidate.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT).equals(normalizedUsr)) {
                    return true;
                }
            }
            return false;
        }
        return std.equalsIgnoreCase(usr);
    }

    public static String computeContentHash(Long subjectId, String stem, String optionsJson) {
        String normalizedStem = stem == null ? "" : stem.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        String normalizedOpts = optionsJson == null ? "" : optionsJson.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        String raw = (subjectId == null ? "0" : subjectId.toString()) + "|" + normalizedStem + "|" + normalizedOpts;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new BusinessException("生成题目指纹失败");
        }
    }

    // ================= 内部辅助方法 =================

    private static String normalizeSingleLetter(String input) {
        String cleaned = input.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return cleaned.isEmpty() ? input.trim().toUpperCase(Locale.ROOT) : cleaned;
    }

    private static String normalizeMultipleLetters(String input) {
        String upper = input.trim().toUpperCase(Locale.ROOT);
        TreeSet<String> letters = new TreeSet<String>();
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            if (c >= 'A' && c <= 'Z') {
                letters.add(String.valueOf(c));
            }
        }
        if (letters.isEmpty()) {
            return upper;
        }
        return String.join(",", letters);
    }

    private static String normalizeJudge(String input) {
        String s = input.trim().toUpperCase(Locale.ROOT);
        if ("正确".equals(s) || "对".equals(s) || "T".equals(s) || "TRUE".equals(s)
                || "Y".equals(s) || "YES".equals(s) || "1".equals(s) || "√".equals(s)) {
            return "TRUE";
        }
        if ("错误".equals(s) || "错".equals(s) || "F".equals(s) || "FALSE".equals(s)
                || "N".equals(s) || "NO".equals(s) || "0".equals(s) || "×".equals(s)) {
            return "FALSE";
        }
        return s;
    }

    private void validateSourceDTO(QuestionSourceSaveDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getSourceName())) {
            throw new BusinessException("题源名称不能为空");
        }
        String type = dto.getSourceType() == null ? "" : dto.getSourceType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_SOURCE_TYPES.contains(type)) {
            throw new BusinessException("不支持的题源类型：" + dto.getSourceType());
        }
    }

    private void applySourceFields(BizQuestionSource entity, QuestionSourceSaveDTO dto) {
        entity.setSourceType(dto.getSourceType().trim().toUpperCase(Locale.ROOT));
        entity.setStageCode(StringUtils.hasText(dto.getStageCode()) ? dto.getStageCode().trim() : "KAOYAN");
        entity.setSubjectId(dto.getSubjectId());
        entity.setSourceName(dto.getSourceName().trim());
        entity.setExamYear(dto.getExamYear());
        entity.setOrganization(dto.getOrganization() != null ? dto.getOrganization().trim() : null);
        entity.setEditionOrRegion(dto.getEditionOrRegion() != null ? dto.getEditionOrRegion().trim() : null);
        int auth = dto.getAuthorityLevel() == null ? 3 : Math.max(1, Math.min(5, dto.getAuthorityLevel()));
        entity.setAuthorityLevel(auth);
        entity.setReferenceUrl(dto.getReferenceUrl() != null ? dto.getReferenceUrl().trim() : null);
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        entity.setVisibility(StringUtils.hasText(dto.getVisibility()) ? dto.getVisibility().trim().toUpperCase(Locale.ROOT) : "PUBLIC");
        entity.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus().trim() : "0");
    }

    private QuestionSourceVO buildSourceVO(BizQuestionSource entity) {
        QuestionSourceVO vo = questionConverter.toSourceVO(entity);
        Map<Long, Integer> countMap = loadSourceQuestionCounts();
        vo.setQuestionCount(countMap.getOrDefault(entity.getSourceId(), 0));
        if (entity.getSubjectId() != null) {
            BizSubject subject = subjectService.getById(entity.getSubjectId());
            if (subject != null) {
                vo.setSubjectName(subject.getSubjectName());
            }
        }
        return vo;
    }
    private void validateQuestionDTO(QuestionSaveDTO dto) {
        if (dto == null) {
            throw new BusinessException("题目数据不能为空");
        }
        if (dto.getSubjectId() == null) {
            throw new BusinessException("请选择所属科目");
        }
        if (!StringUtils.hasText(dto.getStem())) {
            throw new BusinessException("题干内容不能为空");
        }
        if (!StringUtils.hasText(dto.getAnswer())) {
            throw new BusinessException("参考答案不能为空");
        }
        String type = dto.getQuestionType() == null ? "SINGLE" : dto.getQuestionType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_QUESTION_TYPES.contains(type)) {
            throw new BusinessException("不支持的题目类型：" + dto.getQuestionType());
        }
    }

    private String resolveOptionsJson(QuestionSaveDTO dto) {
        if (dto.getOptions() != null && !dto.getOptions().isEmpty()) {
            try {
                return objectMapper.writeValueAsString(dto.getOptions());
            } catch (Exception e) {
                throw new BusinessException("选项序列化失败");
            }
        }
        if (StringUtils.hasText(dto.getOptionsJson())) {
            return dto.getOptionsJson().trim();
        }
        return null;
    }

    private void ensureNoDuplicateHash(Long subjectId, String contentHash, Long excludeQuestionId) {
        LambdaQueryWrapper<BizQuestion> qw = new LambdaQueryWrapper<BizQuestion>()
                .eq(BizQuestion::getSubjectId, subjectId)
                .eq(BizQuestion::getContentHash, contentHash);
        if (excludeQuestionId != null) {
            qw.ne(BizQuestion::getQuestionId, excludeQuestionId);
        }
        Long dup = questionMapper.selectCount(qw);
        if (dup != null && dup > 0) {
            throw new BusinessException("同科目下已存在题干与选项完全相同的题目，请检查去重");
        }
    }

    private void applyQuestionFields(BizQuestion entity, QuestionSaveDTO dto, String optionsJson, String contentHash) {
        entity.setSubjectId(dto.getSubjectId());
        entity.setChapterId(dto.getChapterId());
        entity.setStageCode(StringUtils.hasText(dto.getStageCode()) ? dto.getStageCode().trim() : "KAOYAN");
        entity.setQuestionType(StringUtils.hasText(dto.getQuestionType())
                ? dto.getQuestionType().trim().toUpperCase(Locale.ROOT) : "SINGLE");
        entity.setSourceId(dto.getSourceId());
        Integer sourceYear = dto.getSourceYear();
        if (sourceYear == null && dto.getSourceId() != null) {
            BizQuestionSource src = sourceMapper.selectById(dto.getSourceId());
            if (src != null) {
                sourceYear = src.getExamYear();
            }
        }
        entity.setSourceYear(sourceYear);
        entity.setSourceDetail(dto.getSourceDetail() != null ? dto.getSourceDetail().trim() : null);
        entity.setOriginalQuestionNo(dto.getOriginalQuestionNo() != null ? dto.getOriginalQuestionNo().trim() : null);
        entity.setSourceUrl(dto.getSourceUrl() != null ? dto.getSourceUrl().trim() : null);
        entity.setMaterialId(dto.getMaterialId());
        entity.setParentQuestionId(dto.getParentQuestionId());
        entity.setVariationType(StringUtils.hasText(dto.getVariationType())
                ? dto.getVariationType().trim().toUpperCase(Locale.ROOT) : "ORIGINAL");
        entity.setStem(dto.getStem().trim());
        entity.setOptionsJson(optionsJson);
        entity.setAnswer(dto.getAnswer().trim());
        entity.setAnalysis(dto.getAnalysis() != null ? dto.getAnalysis().trim() : null);
        entity.setScoringRubricJson(dto.getScoringRubricJson());
        int diff = dto.getDifficultyLevel() == null ? 3 : Math.max(1, Math.min(5, dto.getDifficultyLevel()));
        entity.setDifficultyLevel(diff);
        entity.setExamFrequency(dto.getExamFrequency() == null ? 1 : Math.max(0, dto.getExamFrequency()));
        entity.setContentHash(contentHash);
        entity.setScope(StringUtils.hasText(dto.getScope()) ? dto.getScope().trim().toUpperCase(Locale.ROOT) : "OFFICIAL");
        entity.setAuditStatus(StringUtils.hasText(dto.getAuditStatus()) ? dto.getAuditStatus().trim().toUpperCase(Locale.ROOT) : "APPROVED");
        entity.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus().trim() : "0");
    }

    private void replaceQuestionCardLinks(Long questionId, Long userId, List<QuestionCardRelDTO> cardLinks) {
        cardRelMapper.delete(new LambdaQueryWrapper<BizQuestionCardRel>()
                .eq(BizQuestionCardRel::getQuestionId, questionId));
        if (cardLinks == null || cardLinks.isEmpty()) {
            return;
        }
        Set<String> seenKeys = new HashSet<String>();
        int idx = 0;
        for (QuestionCardRelDTO link : cardLinks) {
            if (link == null || link.getCardId() == null) {
                continue;
            }
            String optionKey = normalizeOptionKey(link.getOptionKey());
            String uniqueKey = link.getCardId() + "#" + optionKey;
            if (!seenKeys.add(uniqueKey)) {
                continue;
            }
            BizQuestionCardRel rel = new BizQuestionCardRel();
            rel.setQuestionId(questionId);
            rel.setCardId(link.getCardId());
            rel.setRelationRole(normalizeRole(link.getRelationRole()));
            rel.setOptionKey(optionKey);
            rel.setWeight(link.getWeight() != null ? link.getWeight() : BigDecimal.ONE);
            rel.setRelationNote(link.getRelationNote() != null ? link.getRelationNote().trim() : null);
            rel.setLinkSource(StringUtils.hasText(link.getLinkSource())
                    ? link.getLinkSource().trim().toUpperCase(Locale.ROOT) : "MANUAL");
            rel.setAuditStatus(StringUtils.hasText(link.getAuditStatus())
                    ? link.getAuditStatus().trim().toUpperCase(Locale.ROOT) : "APPROVED");
            rel.setSortOrder(link.getSortOrder() != null ? link.getSortOrder() : idx);
            rel.setCreateBy(userId);
            cardRelMapper.insert(rel);
            idx++;
        }
    }

    private QuestionQueryDTO normalizeQuery(QuestionQueryDTO query, boolean learnerMode) {
        QuestionQueryDTO safe = new QuestionQueryDTO();
        if (query != null) {
            safe.setSubjectId(query.getSubjectId());
            safe.setChapterId(query.getChapterId());
            safe.setSourceId(query.getSourceId());
            safe.setSourceType(StringUtils.hasText(query.getSourceType())
                    ? query.getSourceType().trim().toUpperCase(Locale.ROOT) : null);
            safe.setSourceYear(query.getSourceYear());
            safe.setQuestionType(StringUtils.hasText(query.getQuestionType())
                    ? query.getQuestionType().trim().toUpperCase(Locale.ROOT) : null);
            safe.setDifficultyLevel(query.getDifficultyLevel());
            safe.setCardId(query.getCardId());
            safe.setKeyword(StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null);
            safe.setOnlyUnlinked(query.getOnlyUnlinked());
            safe.setUserFilter(StringUtils.hasText(query.getUserFilter())
                    ? query.getUserFilter().trim().toUpperCase(Locale.ROOT) : "ALL");
            safe.setMistakeReason(StringUtils.hasText(query.getMistakeReason())
                    ? query.getMistakeReason().trim().toUpperCase(Locale.ROOT) : null);
            safe.setParentQuestionId(query.getParentQuestionId());
            safe.setMaterialId(query.getMaterialId());
            safe.setStatus(query.getStatus());
            safe.setPageNum(query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum());
            safe.setPageSize(query.getPageSize() == null || query.getPageSize() < 1 ? 15 : Math.min(query.getPageSize(), 100));
        } else {
            safe.setPageNum(1);
            safe.setPageSize(15);
            safe.setUserFilter("ALL");
        }
        if (learnerMode) {
            safe.setStatus("0");
            safe.setOnlyUnlinked(null);
        }
        return safe;
    }

    private Page<QuestionVO> toQuestionVOPage(IPage<BizQuestion> rawPage, Long userId, boolean includePendingLinks) {
        Page<QuestionVO> voPage = new Page<QuestionVO>(rawPage.getCurrent(), rawPage.getSize(), rawPage.getTotal());
        voPage.setRecords(hydrateQuestions(rawPage.getRecords(), userId, includePendingLinks));
        return voPage;
    }

    private List<QuestionVO> hydrateQuestions(List<BizQuestion> entities, Long userId, boolean includePendingLinks) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> questionIds = new ArrayList<Long>(entities.size());
        Set<Long> sourceIds = new HashSet<Long>();
        Set<Long> materialIds = new HashSet<Long>();
        for (BizQuestion e : entities) {
            questionIds.add(e.getQuestionId());
            if (e.getSourceId() != null) {
                sourceIds.add(e.getSourceId());
            }
            if (e.getMaterialId() != null) {
                materialIds.add(e.getMaterialId());
            }
        }

        Map<Long, String> subjectMap = loadSubjectNameMap();
        Map<Long, BizQuestionSource> sourceMap = loadSourcesByIds(sourceIds);
        Map<Long, BizQuestionMaterial> materialMap = loadMaterialsByIds(materialIds);

        List<BizQuestionCardRel> allRels = cardRelMapper.selectByQuestionIds(questionIds, !includePendingLinks);
        List<QuestionCardLinkVO> allLinkVOs = hydrateCardLinks(allRels, userId, false);
        Map<Long, List<QuestionCardLinkVO>> linkMap = new HashMap<Long, List<QuestionCardLinkVO>>();
        for (QuestionCardLinkVO linkVO : allLinkVOs) {
            List<QuestionCardLinkVO> bucket = linkMap.get(linkVO.getQuestionId());
            if (bucket == null) {
                bucket = new ArrayList<QuestionCardLinkVO>();
                linkMap.put(linkVO.getQuestionId(), bucket);
            }
            bucket.add(linkVO);
        }

        Map<Long, QuestionUserStatVO> statMap = loadUserStatsMap(userId, questionIds);

        List<QuestionVO> result = new ArrayList<QuestionVO>(entities.size());
        for (BizQuestion e : entities) {
            QuestionVO vo = questionConverter.toQuestionVO(e);
            vo.setSubjectName(subjectMap.get(e.getSubjectId()));
            if (e.getSourceId() != null && sourceMap.containsKey(e.getSourceId())) {
                BizQuestionSource src = sourceMap.get(e.getSourceId());
                vo.setSourceName(src.getSourceName());
                vo.setSourceType(src.getSourceType());
                vo.setOrganization(src.getOrganization());
                vo.setEditionOrRegion(src.getEditionOrRegion());
                vo.setAuthorityLevel(src.getAuthorityLevel());
                if (vo.getSourceYear() == null) {
                    vo.setSourceYear(src.getExamYear());
                }
            }
            if (e.getMaterialId() != null && materialMap.containsKey(e.getMaterialId())) {
                BizQuestionMaterial mat = materialMap.get(e.getMaterialId());
                vo.setMaterialTitle(mat.getTitle());
                vo.setMaterialType(mat.getMaterialType());
                vo.setMaterialContent(mat.getMaterialContent());
            }
            vo.setOptions(parseOptionsJson(e.getOptionsJson()));
            List<QuestionCardLinkVO> links = linkMap.get(e.getQuestionId());
            vo.setCardLinks(links != null ? links : Collections.<QuestionCardLinkVO>emptyList());
            vo.setUserStat(statMap.get(e.getQuestionId()));
            result.add(vo);
        }
        return result;
    }

    private List<QuestionCardLinkVO> hydrateCardLinks(List<BizQuestionCardRel> rels, Long userId, boolean includeQuestionStem) {
        if (rels == null || rels.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> cardIds = new HashSet<Long>();
        Set<Long> questionIds = new HashSet<Long>();
        for (BizQuestionCardRel rel : rels) {
            if (rel.getCardId() != null) {
                cardIds.add(rel.getCardId());
            }
            if (includeQuestionStem && rel.getQuestionId() != null) {
                questionIds.add(rel.getQuestionId());
            }
        }

        Map<Long, BizCard> cardMap = new HashMap<Long, BizCard>();
        if (!cardIds.isEmpty()) {
            List<BizCard> cards = cardService.listByIds(cardIds);
            if (cards != null) {
                for (BizCard c : cards) {
                    cardMap.put(c.getCardId(), c);
                }
            }
        }

        Map<Long, String> questionStemMap = new HashMap<Long, String>();
        if (includeQuestionStem && !questionIds.isEmpty()) {
            List<BizQuestion> questions = questionMapper.selectBatchIds(questionIds);
            if (questions != null) {
                for (BizQuestion q : questions) {
                    questionStemMap.put(q.getQuestionId(), q.getStem());
                }
            }
        }

        Map<Long, Integer> masteryMap = new HashMap<Long, Integer>();
        if (userId != null && !cardIds.isEmpty()) {
            List<BizUserProgress> progresses = userProgressService.list(
                    new LambdaQueryWrapper<BizUserProgress>()
                            .eq(BizUserProgress::getUserId, userId)
                            .in(BizUserProgress::getCardId, cardIds));
            if (progresses != null) {
                for (BizUserProgress p : progresses) {
                    masteryMap.put(p.getCardId(), p.getStatus());
                }
            }
        }

        Map<Long, String> subjectMap = loadSubjectNameMap();
        List<QuestionCardLinkVO> result = new ArrayList<QuestionCardLinkVO>(rels.size());
        for (BizQuestionCardRel rel : rels) {
            QuestionCardLinkVO vo = questionConverter.toCardLinkVO(rel);
            if (includeQuestionStem) {
                vo.setQuestionStem(questionStemMap.get(rel.getQuestionId()));
            }
            BizCard card = cardMap.get(rel.getCardId());
            if (card != null) {
                vo.setCardFront(card.getFrontContent());
                vo.setCardBack(card.getBackContent());
                vo.setCardType(card.getCardType());
                vo.setSubjectId(card.getSubjectId());
                vo.setSubjectName(subjectMap.get(card.getSubjectId()));
                vo.setCardDifficulty(card.getDifficultyLevel());
            }
            if (userId != null) {
                vo.setUserMasteryStatus(masteryMap.getOrDefault(rel.getCardId(), 0));
            }
            result.add(vo);
        }
        return result;
    }

    private Map<Long, Integer> loadSourceQuestionCounts() {
        List<Map<String, Object>> rows = sourceMapper.countQuestionsGroupBySource();
        Map<Long, Integer> map = new HashMap<Long, Integer>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object sid = row.get("sourceId");
                Object cnt = row.get("cnt");
                if (sid != null && cnt != null) {
                    map.put(Long.valueOf(sid.toString()), Integer.valueOf(cnt.toString()));
                }
            }
        }
        return map;
    }

    private Map<Long, String> loadSubjectNameMap() {
        List<BizSubject> subjects = subjectService.list();
        Map<Long, String> map = new HashMap<Long, String>();
        if (subjects != null) {
            for (BizSubject s : subjects) {
                map.put(s.getSubjectId(), s.getSubjectName());
            }
        }
        return map;
    }

    private Map<Long, BizQuestionSource> loadSourcesByIds(Set<Long> sourceIds) {
        if (sourceIds == null || sourceIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizQuestionSource> list = sourceMapper.selectBatchIds(sourceIds);
        Map<Long, BizQuestionSource> map = new HashMap<Long, BizQuestionSource>();
        if (list != null) {
            for (BizQuestionSource s : list) {
                map.put(s.getSourceId(), s);
            }
        }
        return map;
    }

    private Set<Long> extractMaterialSourceIds(List<BizQuestionMaterial> list) {
        Set<Long> ids = new HashSet<Long>();
        for (BizQuestionMaterial m : list) {
            if (m.getSourceId() != null) {
                ids.add(m.getSourceId());
            }
        }
        return ids;
    }

    private Map<Long, BizQuestionMaterial> loadMaterialsByIds(Set<Long> materialIds) {
        if (materialIds == null || materialIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizQuestionMaterial> list = materialMapper.selectBatchIds(materialIds);
        Map<Long, BizQuestionMaterial> map = new HashMap<Long, BizQuestionMaterial>();
        if (list != null) {
            for (BizQuestionMaterial m : list) {
                map.put(m.getMaterialId(), m);
            }
        }
        return map;
    }

    private Map<Long, QuestionUserStatVO> loadUserStatsMap(Long userId, List<Long> questionIds) {
        if (userId == null || questionIds == null || questionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizUserQuestionStat> stats = userStatMapper.selectList(
                new LambdaQueryWrapper<BizUserQuestionStat>()
                        .eq(BizUserQuestionStat::getUserId, userId)
                        .in(BizUserQuestionStat::getQuestionId, questionIds));
        Map<Long, QuestionUserStatVO> map = new HashMap<Long, QuestionUserStatVO>();
        if (stats != null) {
            for (BizUserQuestionStat stat : stats) {
                map.put(stat.getQuestionId(), questionConverter.toUserStatVO(stat));
            }
        }
        return map;
    }

    private List<QuestionOptionDTO> parseOptionsJson(String optionsJson) {
        if (!StringUtils.hasText(optionsJson)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(optionsJson, new TypeReference<List<QuestionOptionDTO>>() {
            });
        } catch (Exception ex) {
            log.debug("Failed to parse optionsJson: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private String normalizeRole(String role) {
        if (!StringUtils.hasText(role)) {
            return "PRIMARY";
        }
        String r = role.trim().toUpperCase(Locale.ROOT);
        if (!VALID_RELATION_ROLES.contains(r)) {
            throw new BusinessException("不支持的题卡关联角色：" + role);
        }
        return r;
    }

    private String normalizeOptionKey(String optionKey) {
        if (!StringUtils.hasText(optionKey)) {
            return "";
        }
        return optionKey.trim().toUpperCase(Locale.ROOT);
    }

    private Set<String> extractTokens(String text) {
        if (!StringUtils.hasText(text)) {
            return Collections.emptySet();
        }
        Set<String> tokens = new LinkedHashSet<String>();
        Matcher m = TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String segment = m.group();
            if (segment.matches("[a-z0-9_+\\-#]{2,}")) {
                tokens.add(segment);
            } else {
                // 对中文连续片段切出 2~4 字核心词块，兼顾专有名词（如 "红黑树"、"时间复杂度"、"压疮"）
                if (segment.length() <= 6 && !STOP_WORDS.contains(segment)) {
                    tokens.add(segment);
                }
                for (int len = 2; len <= Math.min(4, segment.length()); len++) {
                    for (int i = 0; i <= segment.length() - len; i++) {
                        String gram = segment.substring(i, i + len);
                        if (!STOP_WORDS.contains(gram)) {
                            tokens.add(gram);
                        }
                    }
                }
            }
        }
        return tokens;
    }

    private ScoredCardCandidate scoreCardMatch(BizCard card, String questionTextLower, Set<String> questionTokens) {
        String front = card.getFrontContent() == null ? "" : card.getFrontContent().toLowerCase(Locale.ROOT);
        String back = card.getBackContent() == null ? "" : card.getBackContent().toLowerCase(Locale.ROOT);

        Set<String> frontTokens = extractTokens(front);
        Set<String> backTokens = extractTokens(back);

        double score = 0.0;
        LinkedHashSet<String> matched = new LinkedHashSet<String>();

        for (String token : frontTokens) {
            if (token.length() >= 2 && questionTextLower.contains(token)) {
                score += token.length() >= 3 ? 0.24 : 0.14;
                if (matched.size() < 4 && token.length() >= 2) {
                    matched.add(token);
                }
            }
        }
        int backHits = 0;
        for (String token : backTokens) {
            if (token.length() >= 2 && questionTokens.contains(token)) {
                backHits++;
                if (matched.size() < 4 && token.length() >= 3) {
                    matched.add(token);
                }
            }
        }
        score += Math.min(0.45, backHits * 0.04);

        if (score <= 0.0) {
            return null;
        }
        ScoredCardCandidate candidate = new ScoredCardCandidate();
        candidate.card = card;
        candidate.score = Math.min(0.98, score);
        candidate.matchedKeywords = new ArrayList<String>(matched);
        return candidate;
    }

    private static class ScoredCardCandidate {
        BizCard card;
        double score;
        List<String> matchedKeywords;
    }
}
