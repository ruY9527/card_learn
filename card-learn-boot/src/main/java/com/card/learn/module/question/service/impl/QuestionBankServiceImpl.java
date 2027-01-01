package com.card.learn.module.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.model.dto.PaperImportFromBankDTO;
import com.card.learn.module.question.model.dto.QuestionAttemptDTO;
import com.card.learn.module.question.model.dto.QuestionCardRelDTO;
import com.card.learn.module.question.model.dto.QuestionImportDTO;
import com.card.learn.module.question.model.dto.QuestionMaterialSaveDTO;
import com.card.learn.module.question.model.dto.QuestionQueryDTO;
import com.card.learn.module.question.model.dto.QuestionRelAuditBatchDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.dto.QuestionSourceSaveDTO;
import com.card.learn.module.question.model.dto.QuestionStatUpdateDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import com.card.learn.module.question.model.vo.CardExamMetaVO;
import com.card.learn.module.question.model.vo.CardQuestionNoteVO;
import com.card.learn.module.question.model.vo.CardQuestionSummaryVO;
import com.card.learn.module.question.model.vo.ChapterQuestionSummaryVO;
import com.card.learn.module.question.model.vo.QuestionAttemptResultVO;
import com.card.learn.module.question.model.vo.QuestionBackupItemVO;
import com.card.learn.module.question.model.vo.QuestionBankHealthVO;
import com.card.learn.module.question.model.vo.QuestionBankStatsVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionImportPreviewVO;
import com.card.learn.module.question.model.vo.QuestionMaterialVO;
import com.card.learn.module.question.model.vo.QuestionMistakeStatsVO;
import com.card.learn.module.question.model.vo.QuestionPeriodMetricsVO;
import com.card.learn.module.question.model.vo.QuestionSourceVO;
import com.card.learn.module.question.model.vo.QuestionTodaySummaryVO;
import com.card.learn.module.question.model.vo.QuestionUserStatVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import com.card.learn.module.question.service.IQuestionBankService;
import com.card.learn.module.question.support.QuestionGradingSupport;
import com.card.learn.module.question.support.QuestionHydrationSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 统一题库核心服务门面（题目 CRUD + 委派题源/材料、刷题闭环、批导与组卷子组件）
 */
@Service
@RequiredArgsConstructor
public class QuestionBankServiceImpl implements IQuestionBankService {

    private static final Set<String> VALID_QUESTION_TYPES = new HashSet<String>(Arrays.asList(
            "SINGLE", "MULTIPLE", "JUDGE", "FILL_BLANK", "ESSAY", "CODE", "CASE_SUB"
    ));

    private final BizQuestionSourceMapper sourceMapper;
    private final BizQuestionMapper questionMapper;
    private final BizQuestionCardRelMapper cardRelMapper;
    private final QuestionHydrationSupport hydrationSupport;
    private final QuestionSourceMaterialHelper sourceMaterialHelper;
    private final QuestionDrillHelper drillHelper;
    private final QuestionImportAndLinkHelper importAndLinkHelper;
    private final QuestionClosedLoopHelper closedLoopHelper;

    // ================= 题源与共享材料 =================

    @Override
    public List<QuestionSourceVO> listSources(Long subjectId, String sourceType, String keyword, boolean onlyEnabled) {
        return sourceMaterialHelper.listSources(subjectId, sourceType, keyword, onlyEnabled);
    }

    @Override
    public QuestionSourceVO createSource(Long userId, QuestionSourceSaveDTO dto) {
        return sourceMaterialHelper.createSource(userId, dto);
    }

    @Override
    public QuestionSourceVO updateSource(Long sourceId, QuestionSourceSaveDTO dto) {
        return sourceMaterialHelper.updateSource(sourceId, dto);
    }

    @Override
    public void deleteSource(Long sourceId) {
        sourceMaterialHelper.deleteSource(sourceId);
    }

    @Override
    public List<QuestionMaterialVO> listMaterials(Long subjectId, Long sourceId) {
        return sourceMaterialHelper.listMaterials(subjectId, sourceId);
    }

    @Override
    public QuestionMaterialVO createMaterial(Long userId, QuestionMaterialSaveDTO dto) {
        return sourceMaterialHelper.createMaterial(userId, dto);
    }

    @Override
    public QuestionMaterialVO updateMaterial(Long materialId, QuestionMaterialSaveDTO dto) {
        return sourceMaterialHelper.updateMaterial(materialId, dto);
    }

    @Override
    public void deleteMaterial(Long materialId) {
        sourceMaterialHelper.deleteMaterial(materialId);
    }

    // ================= 题目 CRUD 与检索 =================

    @Override
    public Page<QuestionVO> pageAdminQuestions(QuestionQueryDTO query) {
        QuestionQueryDTO safe = hydrationSupport.normalizeQuery(query, false);
        IPage<BizQuestion> rawPage = questionMapper.selectQuestionPage(
                new Page<BizQuestion>(safe.getPageNum(), safe.getPageSize()), safe, null);
        return hydrationSupport.toQuestionVOPage(rawPage, null, true);
    }

    @Override
    public Page<QuestionVO> pageLearnerQuestions(QuestionQueryDTO query, Long userId) {
        QuestionQueryDTO safe = hydrationSupport.normalizeQuery(query, true);
        IPage<BizQuestion> rawPage = questionMapper.selectQuestionPage(
                new Page<BizQuestion>(safe.getPageNum(), safe.getPageSize()), safe, userId);
        return hydrationSupport.toQuestionVOPage(rawPage, userId, false);
    }

    @Override
    public QuestionVO getQuestionDetail(Long questionId, Long userId, boolean includePendingLinks) {
        BizQuestion entity = questionMapper.selectById(questionId);
        if (entity == null) {
            throw new BusinessException("题目不存在");
        }
        return hydrationSupport.hydrateQuestions(Collections.singletonList(entity), userId, includePendingLinks).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionVO createQuestion(Long userId, QuestionSaveDTO dto) {
        validateQuestionDTO(dto);
        String optionsJson = hydrationSupport.resolveOptionsJson(dto);
        String contentHash = QuestionGradingSupport.computeContentHash(dto.getSubjectId(), dto.getStem(), optionsJson);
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
        String optionsJson = hydrationSupport.resolveOptionsJson(dto);
        String contentHash = QuestionGradingSupport.computeContentHash(dto.getSubjectId(), dto.getStem(), optionsJson);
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
        if (questionMapper.selectById(questionId) == null) {
            throw new BusinessException("题目不存在");
        }
        questionMapper.deleteById(questionId);
    }

    // ================= 题卡关联、批量导入与组卷 =================

    @Override
    public QuestionCardLinkVO upsertCardRelation(Long questionId, Long userId, QuestionCardRelDTO dto) {
        return importAndLinkHelper.upsertCardRelation(questionId, userId, dto);
    }

    @Override
    public void deleteCardRelation(Long relId) {
        importAndLinkHelper.deleteCardRelation(relId);
    }

    @Override
    public Page<QuestionCardLinkVO> pagePendingRelations(Integer pageNum, Integer pageSize) {
        return importAndLinkHelper.pagePendingRelations(pageNum, pageSize);
    }

    @Override
    public int batchAuditRelations(QuestionRelAuditBatchDTO dto) {
        return importAndLinkHelper.batchAuditRelations(dto);
    }

    @Override
    public List<QuestionCardLinkVO> suggestCardLinks(Long questionId, int limit, boolean persistPending, Long userId) {
        return importAndLinkHelper.suggestCardLinks(questionId, limit, persistPending, userId);
    }

    @Override
    public Map<Long, Integer> countQuestionsByCardIds(List<Long> cardIds) {
        return importAndLinkHelper.countQuestionsByCardIds(cardIds);
    }

    @Override
    public QuestionImportPreviewVO previewImport(QuestionImportDTO dto) {
        return importAndLinkHelper.previewImport(dto);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionImportPreviewVO commitImport(Long userId, QuestionImportDTO dto) {
        return importAndLinkHelper.commitImport(userId, dto, q -> createQuestion(userId, q).getQuestionId());
    }

    @Override
    public Map<String, Integer> batchSuggestUnlinkedQuestions(Long subjectId, int maxQuestions, Long userId) {
        return importAndLinkHelper.batchSuggestUnlinkedQuestions(subjectId, maxQuestions, userId);
    }

    @Override
    public int importQuestionsToExamPaper(Long paperId, PaperImportFromBankDTO dto) {
        return importAndLinkHelper.importQuestionsToExamPaper(paperId, dto);
    }

    // ================= 学习端闭环 =================

    @Override
    public CardQuestionSummaryVO getCardQuestions(Long cardId, Long userId) {
        return drillHelper.getCardQuestions(cardId, userId);
    }

    @Override
    public List<QuestionCardLinkVO> getQuestionLinkedCards(Long questionId, Long userId) {
        return drillHelper.getQuestionLinkedCards(questionId, userId);
    }

    @Override
    public QuestionAttemptResultVO submitAttempt(Long questionId, Long userId, QuestionAttemptDTO dto) {
        return drillHelper.submitAttempt(questionId, userId, dto);
    }

    @Override
    public QuestionUserStatVO updateUserQuestionStat(Long questionId, Long userId, QuestionStatUpdateDTO dto) {
        return drillHelper.updateUserQuestionStat(questionId, userId, dto);
    }

    @Override
    public QuestionBankStatsVO getBankStats(Long userId) {
        return drillHelper.getBankStats(userId);
    }

    @Override
    public Map<Long, CardExamMetaVO> getCardExamMetaMap(List<Long> cardIds) {
        return drillHelper.getCardExamMetaMap(cardIds);
    }

    @Override
    public void demoteCardForReview(Long cardId, Long userId) {
        drillHelper.demoteCardForReview(cardId, userId);
    }

    @Override
    public List<QuestionVO> getRelatedQuestions(Long questionId, Long userId, int limit) {
        return drillHelper.getRelatedQuestions(questionId, userId, limit);
    }

    @Override
    public QuestionMistakeStatsVO getMistakeStats(Long userId) {
        return drillHelper.getMistakeStats(userId);
    }

    // ================= v7.4 深度闭环 =================

    @Override
    public QuestionTodaySummaryVO getTodaySummary(Long userId) {
        return closedLoopHelper.getTodaySummary(userId);
    }

    @Override
    public List<ChapterQuestionSummaryVO> getChapterQuestionSummaries(Long subjectId, Long userId) {
        return closedLoopHelper.getChapterQuestionSummaries(subjectId, userId);
    }

    @Override
    public List<CardQuestionNoteVO> getCardQuestionNotesBridge(Long cardId, Long userId) {
        return closedLoopHelper.getCardQuestionNotesBridge(cardId, userId);
    }

    @Override
    public QuestionBankHealthVO getQuestionBankHealth() {
        return closedLoopHelper.getQuestionBankHealth();
    }

    @Override
    public int cleanOrphanCardRelations() {
        return closedLoopHelper.cleanOrphanCardRelations();
    }

    @Override
    public void syncExamAnswerToBank(Long userId, Long legacyExamQuestionId, String userAnswer, boolean isCorrect) {
        closedLoopHelper.syncExamAnswerToBank(userId, legacyExamQuestionId, userAnswer, isCorrect);
    }

    @Override
    public QuestionPeriodMetricsVO getPeriodMetrics(Long userId, LocalDateTime startTime, LocalDateTime endTime) {
        return closedLoopHelper.getPeriodMetrics(userId, startTime, endTime);
    }

    @Override
    public List<QuestionBackupItemVO> exportUserQuestionStats(Long userId) {
        return closedLoopHelper.exportUserQuestionStats(userId);
    }

    // ================= 兼容静态委托 =================

    public static boolean gradeAnswer(String questionType, String standardAnswer, String userAnswer) {
        return QuestionGradingSupport.gradeAnswer(questionType, standardAnswer, userAnswer);
    }

    public static String computeContentHash(Long subjectId, String stem, String optionsJson) {
        return QuestionGradingSupport.computeContentHash(subjectId, stem, optionsJson);
    }

    public static List<QuestionSaveDTO> parseMarkdownQuestions(String raw, Long defaultSubjectId, Long defaultSourceId) {
        return QuestionGradingSupport.parseMarkdownQuestions(raw, defaultSubjectId, defaultSourceId);
    }

    // ================= 内部校验与赋值 =================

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
        entity.setDifficultyLevel(dto.getDifficultyLevel() == null ? 3 : Math.max(1, Math.min(5, dto.getDifficultyLevel())));
        entity.setExamFrequency(dto.getExamFrequency() == null ? 1 : Math.max(0, dto.getExamFrequency()));
        entity.setContentHash(contentHash);
        entity.setScope(StringUtils.hasText(dto.getScope()) ? dto.getScope().trim().toUpperCase(Locale.ROOT) : "OFFICIAL");
        entity.setAuditStatus(StringUtils.hasText(dto.getAuditStatus()) ? dto.getAuditStatus().trim().toUpperCase(Locale.ROOT) : "APPROVED");
        entity.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus().trim() : "0");
    }

    private void replaceQuestionCardLinks(Long questionId, Long userId, List<QuestionCardRelDTO> cardLinks) {
        cardRelMapper.delete(new LambdaQueryWrapper<BizQuestionCardRel>().eq(BizQuestionCardRel::getQuestionId, questionId));
        if (cardLinks == null || cardLinks.isEmpty()) {
            return;
        }
        Set<String> seenKeys = new HashSet<String>();
        int idx = 0;
        for (QuestionCardRelDTO link : cardLinks) {
            if (link == null || link.getCardId() == null) {
                continue;
            }
            String optionKey = hydrationSupport.normalizeOptionKey(link.getOptionKey());
            if (!seenKeys.add(link.getCardId() + "#" + optionKey)) {
                continue;
            }
            BizQuestionCardRel rel = new BizQuestionCardRel();
            rel.setQuestionId(questionId);
            rel.setCardId(link.getCardId());
            rel.setRelationRole(hydrationSupport.normalizeRole(link.getRelationRole()));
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
}
