package com.card.learn.module.question.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 统一题库、题源与双向题卡关联核心服务接口（v7.2）
 */
public interface IQuestionBankService {

    // ================= 题源管理 =================

    List<QuestionSourceVO> listSources(Long subjectId, String sourceType, String keyword, boolean onlyEnabled);

    QuestionSourceVO createSource(Long userId, QuestionSourceSaveDTO dto);

    QuestionSourceVO updateSource(Long sourceId, QuestionSourceSaveDTO dto);

    void deleteSource(Long sourceId);

    // ================= 共享材料/案例管理 =================

    List<QuestionMaterialVO> listMaterials(Long subjectId, Long sourceId);

    QuestionMaterialVO createMaterial(Long userId, QuestionMaterialSaveDTO dto);

    QuestionMaterialVO updateMaterial(Long materialId, QuestionMaterialSaveDTO dto);

    void deleteMaterial(Long materialId);

    // ================= 题目 CRUD 与检索 =================

    Page<QuestionVO> pageAdminQuestions(QuestionQueryDTO query);

    Page<QuestionVO> pageLearnerQuestions(QuestionQueryDTO query, Long userId);

    QuestionVO getQuestionDetail(Long questionId, Long userId, boolean includePendingLinks);

    QuestionVO createQuestion(Long userId, QuestionSaveDTO dto);

    QuestionVO updateQuestion(Long questionId, Long userId, QuestionSaveDTO dto);

    void deleteQuestion(Long questionId);

    // ================= 双向题卡语义关联 =================

    QuestionCardLinkVO upsertCardRelation(Long questionId, Long userId, QuestionCardRelDTO dto);

    void deleteCardRelation(Long relId);

    Page<QuestionCardLinkVO> pagePendingRelations(Integer pageNum, Integer pageSize);

    int batchAuditRelations(QuestionRelAuditBatchDTO dto);

    List<QuestionCardLinkVO> suggestCardLinks(Long questionId, int limit, boolean persistPending, Long userId);

    Map<Long, Integer> countQuestionsByCardIds(List<Long> cardIds);

    // ================= 学习端闭环 =================

    CardQuestionSummaryVO getCardQuestions(Long cardId, Long userId);

    List<QuestionCardLinkVO> getQuestionLinkedCards(Long questionId, Long userId);

    QuestionAttemptResultVO submitAttempt(Long questionId, Long userId, QuestionAttemptDTO dto);

    QuestionUserStatVO updateUserQuestionStat(Long questionId, Long userId, QuestionStatUpdateDTO dto);

    QuestionBankStatsVO getBankStats(Long userId);

    // ================= v7.3 增强扩展 =================

    Map<Long, CardExamMetaVO> getCardExamMetaMap(List<Long> cardIds);

    void demoteCardForReview(Long cardId, Long userId);

    List<QuestionVO> getRelatedQuestions(Long questionId, Long userId, int limit);

    QuestionMistakeStatsVO getMistakeStats(Long userId);

    QuestionImportPreviewVO previewImport(QuestionImportDTO dto);

    QuestionImportPreviewVO commitImport(Long userId, QuestionImportDTO dto);

    Map<String, Integer> batchSuggestUnlinkedQuestions(Long subjectId, int maxQuestions, Long userId);

    int importQuestionsToExamPaper(Long paperId, PaperImportFromBankDTO dto);

    // ================= v7.4 深度闭环扩展 =================

    QuestionTodaySummaryVO getTodaySummary(Long userId);

    List<ChapterQuestionSummaryVO> getChapterQuestionSummaries(Long subjectId, Long userId);

    List<CardQuestionNoteVO> getCardQuestionNotesBridge(Long cardId, Long userId);

    QuestionBankHealthVO getQuestionBankHealth();

    int cleanOrphanCardRelations();

    void syncExamAnswerToBank(Long userId, Long legacyExamQuestionId, String userAnswer, boolean isCorrect);

    QuestionPeriodMetricsVO getPeriodMetrics(Long userId, LocalDateTime startTime, LocalDateTime endTime);

    List<QuestionBackupItemVO> exportUserQuestionStats(Long userId);
}
