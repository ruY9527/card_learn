package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.common.constant.CardType;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.constant.ExamPaperStatus;
import com.card.learn.common.constant.StudyStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.mapper.BizCardDraftMapper;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.learning.exam.ExamAttemptDiscardSupport;
import com.card.learn.module.learning.exam.ExamAttemptResumeSupport;
import com.card.learn.module.learning.exam.ExamPaperScorer;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamPaperMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.dto.ExamSaveAnswerDTO;
import com.card.learn.module.learning.model.dto.ExamToCardsDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamAttemptSummaryVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamQuestionVO;
import com.card.learn.module.learning.model.vo.ExamReportVO;
import com.card.learn.module.learning.model.vo.ExamStartVO;
import com.card.learn.module.learning.service.IExamService;
import com.card.learn.module.learning.service.ILearningService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.card.learn.common.util.Preconditions.requireUser;

/**
 * 学习端真题模考与错题回流服务实现（v2.0）
 */
@Service
@RequiredArgsConstructor
public class ExamServiceImpl implements IExamService {

    private final BizExamPaperMapper paperMapper;
    private final BizExamQuestionMapper questionMapper;
    private final BizExamAttemptMapper attemptMapper;
    private final BizExamAnswerMapper answerMapper;
    private final BizCardDraftMapper cardDraftMapper;
    private final ILearningService learningService;
    private final ObjectMapper objectMapper;
    private final ExamAttemptResumeSupport examAttemptResumeSupport;
    private final ExamAttemptDiscardSupport examAttemptDiscardSupport;

    @Override
    public List<ExamPaperVO> listPublishedPapers(Long userId, Long subjectId) {
        LambdaQueryWrapper<BizExamPaper> qw = new LambdaQueryWrapper<BizExamPaper>()
                .eq(BizExamPaper::getStatus, ExamPaperStatus.PUBLISHED.getCode());
        if (subjectId != null) {
            qw.eq(BizExamPaper::getSubjectId, subjectId);
        }
        qw.orderByDesc(BizExamPaper::getExamYear).orderByDesc(BizExamPaper::getCreateTime);
        List<BizExamPaper> papers = paperMapper.selectList(qw);

        Map<Long, List<BizExamAttempt>> attemptsByPaper = new HashMap<Long, List<BizExamAttempt>>();
        if (userId != null) {
            List<BizExamAttempt> myAttempts = attemptMapper.selectList(
                    new LambdaQueryWrapper<BizExamAttempt>()
                            .eq(BizExamAttempt::getUserId, userId)
                            .eq(BizExamAttempt::getStatus, ExamAttemptStatus.SUBMITTED.getCode()));
            for (BizExamAttempt a : myAttempts) {
                attemptsByPaper.computeIfAbsent(a.getPaperId(), k -> new ArrayList<BizExamAttempt>()).add(a);
            }
        }

        List<ExamPaperVO> result = new ArrayList<ExamPaperVO>(papers.size());
        for (BizExamPaper p : papers) {
            ExamPaperVO vo = ExamPaperServiceImpl.toVO(p);
            List<BizExamAttempt> list = attemptsByPaper.get(p.getPaperId());
            vo.setAttemptCount(list == null ? 0 : list.size());
            if (list != null) {
                BigDecimal best = null;
                for (BizExamAttempt a : list) {
                    if (a.getObtainedScore() != null && (best == null || a.getObtainedScore().compareTo(best) > 0)) {
                        best = a.getObtainedScore();
                    }
                }
                vo.setBestScore(best);
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExamStartVO startAttempt(Long userId, Long paperId) {
        requireUser(userId);
        BizExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null || !ExamPaperStatus.PUBLISHED.getCode().equals(paper.getStatus())) {
            throw new BusinessException("试卷不存在或尚未发布");
        }
        List<BizExamQuestion> questions = loadQuestions(paperId);
        if (questions.isEmpty()) {
            throw new BusinessException("该试卷暂无题目");
        }

        BizExamAttempt attempt = new BizExamAttempt();
        attempt.setPaperId(paperId);
        attempt.setUserId(userId);
        attempt.setStatus(ExamAttemptStatus.IN_PROGRESS.getCode());
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setSpentSeconds(0);
        attempt.setTotalScore(paper.getTotalScore());
        attempt.setCorrectCount(0);
        attempt.setWrongCount(0);
        attemptMapper.insert(attempt);

        ExamStartVO vo = new ExamStartVO();
        vo.setAttemptId(attempt.getAttemptId());
        vo.setPaperId(paperId);
        vo.setTitle(paper.getTitle());
        vo.setDurationMinutes(paper.getDurationMinutes());
        vo.setTotalScore(paper.getTotalScore());
        vo.setStartedAt(attempt.getStartedAt());
        for (BizExamQuestion q : questions) {
            vo.getQuestions().add(toQuestionVO(q, null, false));
        }
        return vo;
    }

    @Override
    public ExamStartVO resumeAttempt(Long userId, Long attemptId) {
        return examAttemptResumeSupport.resumeAttempt(userId, attemptId, LocalDateTime.now());
    }

    @Override
    public List<ExamAttemptSummaryVO> listInProgress(Long userId) {
        return examAttemptResumeSupport.listInProgress(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void discardAttempt(Long userId, Long attemptId) {
        examAttemptDiscardSupport.discardAttempt(userId, attemptId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAnswer(Long userId, Long attemptId, ExamSaveAnswerDTO dto) {
        BizExamAttempt attempt = examAttemptResumeSupport.requireOwnAttempt(userId, attemptId);
        if (!ExamAttemptStatus.IN_PROGRESS.getCode().equals(attempt.getStatus())) {
            throw new BusinessException("该模考已交卷，不能修改答案");
        }
        if (dto == null || dto.getQuestionId() == null) {
            throw new BusinessException("题目ID不能为空");
        }
        BizExamAnswer existing = answerMapper.selectOne(
                new LambdaQueryWrapper<BizExamAnswer>()
                        .eq(BizExamAnswer::getAttemptId, attemptId)
                        .eq(BizExamAnswer::getQuestionId, dto.getQuestionId()));
        if (existing == null) {
            BizExamAnswer ans = new BizExamAnswer();
            ans.setAttemptId(attemptId);
            ans.setQuestionId(dto.getQuestionId());
            ans.setUserAnswer(dto.getUserAnswer());
            ans.setSpentSeconds(dto.getSpentSeconds() == null ? 0 : Math.max(0, dto.getSpentSeconds()));
            answerMapper.insert(ans);
        } else {
            existing.setUserAnswer(dto.getUserAnswer());
            if (dto.getSpentSeconds() != null) {
                existing.setSpentSeconds(Math.max(0, dto.getSpentSeconds()));
            }
            answerMapper.updateById(existing);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExamReportVO submitAttempt(Long userId, Long attemptId) {
        BizExamAttempt attempt = examAttemptResumeSupport.requireOwnAttempt(userId, attemptId);
        BizExamPaper paper = paperMapper.selectById(attempt.getPaperId());
        List<BizExamQuestion> questions = loadQuestions(attempt.getPaperId());
        Map<Long, BizExamAnswer> answerMap = loadAnswerMap(attemptId);

        if (ExamAttemptStatus.IN_PROGRESS.getCode().equals(attempt.getStatus())) {
            for (BizExamQuestion q : questions) {
                BizExamAnswer ans = answerMap.get(q.getQuestionId());
                if (ans == null) {
                    ans = new BizExamAnswer();
                    ans.setAttemptId(attemptId);
                    ans.setQuestionId(q.getQuestionId());
                    ans.setUserAnswer("");
                    ans.setSpentSeconds(0);
                    ExamPaperScorer.ScoreOutcome out = ExamPaperScorer.scoreQuestion(q, "");
                    ans.setIsCorrect(out.getIsCorrect());
                    ans.setScoreAwarded(out.getScoreAwarded());
                    answerMapper.insert(ans);
                    answerMap.put(q.getQuestionId(), ans);
                } else {
                    ExamPaperScorer.ScoreOutcome out = ExamPaperScorer.scoreQuestion(q, ans.getUserAnswer());
                    ans.setIsCorrect(out.getIsCorrect());
                    ans.setScoreAwarded(out.getScoreAwarded());
                    answerMapper.updateById(ans);
                }
            }
        }

        ExamReportVO report = new ExamReportVO();
        report.setAttemptId(attemptId);
        report.setPaperId(attempt.getPaperId());
        report.setTitle(paper == null ? "" : paper.getTitle());
        report.setTotalScore(attempt.getTotalScore());
        ExamPaperScorer.fillDiagnosis(report, questions, answerMap);

        if (ExamAttemptStatus.IN_PROGRESS.getCode().equals(attempt.getStatus())) {
            LocalDateTime now = LocalDateTime.now();
            int spent = attempt.getStartedAt() == null ? 0
                    : (int) Math.max(0L, Duration.between(attempt.getStartedAt(), now).getSeconds());
            attempt.setStatus(ExamAttemptStatus.SUBMITTED.getCode());
            attempt.setSubmittedAt(now);
            attempt.setSpentSeconds(spent);
            attempt.setObtainedScore(report.getObtainedScore());
            attempt.setCorrectCount(report.getCorrectCount());
            attempt.setWrongCount(report.getWrongCount());
            try {
                attempt.setDiagnosisJson(objectMapper.writeValueAsString(report.getTypeAccuracies()));
            } catch (Exception ignored) {
                attempt.setDiagnosisJson("[]");
            }
            attemptMapper.updateById(attempt);
        }
        report.setSpentSeconds(attempt.getSpentSeconds() == null ? 0 : attempt.getSpentSeconds());
        report.setSubmittedAt(attempt.getSubmittedAt());
        for (BizExamQuestion q : questions) {
            report.getQuestions().add(toQuestionVO(q, answerMap.get(q.getQuestionId()), true));
        }
        return report;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> convertWrongToCards(Long userId, Long attemptId, ExamToCardsDTO dto) {
        BizExamAttempt attempt = examAttemptResumeSupport.requireOwnAttempt(userId, attemptId);
        if (!ExamAttemptStatus.SUBMITTED.getCode().equals(attempt.getStatus())) {
            throw new BusinessException("请先交卷再将错题转存为闪卡");
        }
        Map<Long, BizExamAnswer> answerMap = loadAnswerMap(attemptId);
        List<BizExamQuestion> questions = loadQuestions(attempt.getPaperId());
        Set<Long> targetIds = new HashSet<Long>();
        if (dto != null && dto.getQuestionIds() != null && !dto.getQuestionIds().isEmpty()) {
            targetIds.addAll(dto.getQuestionIds());
        } else {
            for (BizExamAnswer a : answerMap.values()) {
                if (Integer.valueOf(0).equals(a.getIsCorrect())) {
                    targetIds.add(a.getQuestionId());
                }
            }
        }
        boolean sync = dto == null || !Boolean.FALSE.equals(dto.getSyncToScheduler());
        int draftsCreated = 0;
        int syncedToScheduler = 0;

        for (BizExamQuestion q : questions) {
            if (!targetIds.contains(q.getQuestionId())) {
                continue;
            }
            BizExamAnswer ans = answerMap.get(q.getQuestionId());
            if (q.getRelatedCardId() != null) {
                if (sync) {
                    SimpleReviewDTO rev = new SimpleReviewDTO();
                    rev.setUserId(userId);
                    rev.setCardId(q.getRelatedCardId());
                    rev.setStatus(StudyStatus.UNLEARNED.getCode());
                    rev.setSource("exam");
                    learningService.submitSimpleReview(rev);
                    syncedToScheduler++;
                }
                if (ans != null) {
                    ans.setConvertedCardId(q.getRelatedCardId());
                    answerMapper.updateById(ans);
                }
            } else {
                BizCardDraft draft = new BizCardDraft();
                draft.setSubjectId(q.getSubjectId() == null ? 0L : q.getSubjectId());
                draft.setChapterId(q.getChapterId());
                draft.setCardType(CardType.QA.getCode());
                draft.setFrontContent(q.getStem());
                String back = "【标准答案】" + q.getAnswer()
                        + (q.getAnalysis() == null || q.getAnalysis().isEmpty() ? "" : "\n\n【解析】" + q.getAnalysis());
                draft.setBackContent(back);
                draft.setDifficultyLevel(q.getDifficultyLevel() == null ? 3 : q.getDifficultyLevel());
                draft.setCreateBy(userId);
                draft.setAuditStatus(CardAuditStatus.PENDING.getCode());
                cardDraftMapper.insert(draft);
                draftsCreated++;
            }
        }
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("draftsCreated", draftsCreated);
        resp.put("syncedToScheduler", syncedToScheduler);
        return resp;
    }

    @Override
    public List<ExamAttemptSummaryVO> listHistory(Long userId) {
        requireUser(userId);
        List<BizExamAttempt> list = attemptMapper.selectList(
                new LambdaQueryWrapper<BizExamAttempt>()
                        .eq(BizExamAttempt::getUserId, userId)
                        .orderByDesc(BizExamAttempt::getStartedAt));
        Map<Long, String> titleMap = new HashMap<Long, String>();
        List<ExamAttemptSummaryVO> result = new ArrayList<ExamAttemptSummaryVO>(list.size());
        for (BizExamAttempt a : list) {
            ExamAttemptSummaryVO vo = new ExamAttemptSummaryVO();
            vo.setAttemptId(a.getAttemptId());
            vo.setPaperId(a.getPaperId());
            String title = titleMap.computeIfAbsent(a.getPaperId(), id -> {
                BizExamPaper p = paperMapper.selectById(id);
                return p == null ? "" : p.getTitle();
            });
            vo.setPaperTitle(title);
            vo.setStatus(a.getStatus());
            vo.setObtainedScore(a.getObtainedScore());
            vo.setTotalScore(a.getTotalScore());
            vo.setCorrectCount(a.getCorrectCount());
            vo.setWrongCount(a.getWrongCount());
            vo.setSpentSeconds(a.getSpentSeconds());
            vo.setStartedAt(a.getStartedAt());
            vo.setSubmittedAt(a.getSubmittedAt());
            result.add(vo);
        }
        return result;
    }

    private List<BizExamQuestion> loadQuestions(Long paperId) {
        return questionMapper.selectList(
                new LambdaQueryWrapper<BizExamQuestion>()
                        .eq(BizExamQuestion::getPaperId, paperId)
                        .orderByAsc(BizExamQuestion::getQuestionNo));
    }

    private Map<Long, BizExamAnswer> loadAnswerMap(Long attemptId) {
        List<BizExamAnswer> list = answerMapper.selectList(
                new LambdaQueryWrapper<BizExamAnswer>().eq(BizExamAnswer::getAttemptId, attemptId));
        Map<Long, BizExamAnswer> map = new HashMap<Long, BizExamAnswer>();
        for (BizExamAnswer a : list) {
            map.put(a.getQuestionId(), a);
        }
        return map;
    }

    private ExamQuestionVO toQuestionVO(BizExamQuestion q, BizExamAnswer ans, boolean includeAnswers) {
        ExamQuestionVO vo = new ExamQuestionVO();
        vo.setQuestionId(q.getQuestionId());
        vo.setPaperId(q.getPaperId());
        vo.setSubjectId(q.getSubjectId());
        vo.setChapterId(q.getChapterId());
        vo.setRelatedCardId(q.getRelatedCardId());
        vo.setQuestionNo(q.getQuestionNo());
        vo.setQuestionType(q.getQuestionType());
        vo.setStem(q.getStem());
        vo.setOptionsJson(q.getOptionsJson());
        vo.setScore(q.getScore());
        vo.setDifficultyLevel(q.getDifficultyLevel());
        if (ans != null) {
            vo.setUserAnswer(ans.getUserAnswer());
            vo.setConvertedCardId(ans.getConvertedCardId());
        }
        if (includeAnswers) {
            vo.setAnswer(q.getAnswer());
            vo.setAnalysis(q.getAnalysis());
            if (ans != null) {
                vo.setIsCorrect(ans.getIsCorrect());
                vo.setScoreAwarded(ans.getScoreAwarded());
            }
        }
        return vo;
    }
}
