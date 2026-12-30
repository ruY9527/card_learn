package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.CardType;
import com.card.learn.common.constant.QuizMode;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.learning.mapper.BizQuizItemMapper;
import com.card.learn.module.learning.mapper.BizQuizSessionMapper;
import com.card.learn.module.learning.model.dto.QuizAnswerDTO;
import com.card.learn.module.learning.model.dto.QuizStartDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.entity.BizQuizItem;
import com.card.learn.module.learning.model.entity.BizQuizSession;
import com.card.learn.module.learning.model.vo.QuizHistoryVO;
import com.card.learn.module.learning.model.vo.QuizItemVO;
import com.card.learn.module.learning.model.vo.QuizReportVO;
import com.card.learn.module.learning.model.vo.QuizStartVO;
import com.card.learn.module.learning.quiz.QuizCandidateLoader;
import com.card.learn.module.learning.quiz.QuizCandidatePool;
import com.card.learn.module.learning.quiz.ReportRow;
import com.card.learn.module.learning.quiz.SprintQuizGenerator;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.learning.service.IQuizService;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 考前冲刺快测服务实现
 */
@Service
@RequiredArgsConstructor
public class QuizServiceImpl implements IQuizService {

    private final BizQuizSessionMapper sessionMapper;

    private final BizQuizItemMapper itemMapper;

    private final QuizCandidateLoader candidateLoader;

    private final ILearningService learningService;

    private ILearnPlatformConfigService platformConfigService;

    @Autowired(required = false)
    public void setPlatformConfigService(ILearnPlatformConfigService platformConfigService) {
        this.platformConfigService = platformConfigService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuizStartVO start(Long userId, QuizStartDTO dto) {
        requireUser(userId);
        if (dto == null) {
            throw new BusinessException("请提供组卷参数");
        }
        QuizMode mode = QuizMode.fromCode(dto.getMode());
        int defaultCount = (platformConfigService != null && platformConfigService.getConfig() != null
                && platformConfigService.getConfig().getQuiz() != null)
                ? platformConfigService.getConfig().getQuiz().getDefaultCount() : 10;
        int count = dto.getCount() == null ? defaultCount : dto.getCount();
        QuizCandidatePool pool = candidateLoader.load(userId, mode, dto);
        List<BizCard> cards = SprintQuizGenerator.generate(pool, mode, count);

        BizQuizSession session = new BizQuizSession();
        session.setUserId(userId);
        session.setMode(mode.getCode());
        session.setSubjectId(dto.getSubjectId());
        session.setChapterId(dto.getChapterId());
        session.setDeckId(dto.getDeckId());
        session.setTotalCount(cards.size());
        session.setAnsweredCount(0);
        session.setCorrectCount(0);
        session.setFuzzyCount(0);
        session.setWrongCount(0);
        session.setTimeSpentSec(0);
        session.setTimeLimitSec(dto.getTimeLimitSec());
        session.setStatus(BizQuizSession.STATUS_IN_PROGRESS);
        session.setStartTime(LocalDateTime.now());
        sessionMapper.insert(session);

        QuizStartVO vo = new QuizStartVO();
        vo.setSessionId(session.getSessionId());
        vo.setMode(mode.getCode());
        vo.setTotalCount(cards.size());
        vo.setTimeLimitSec(dto.getTimeLimitSec());
        int seq = 1;
        for (BizCard card : cards) {
            BizQuizItem item = new BizQuizItem();
            item.setSessionId(session.getSessionId());
            item.setCardId(card.getCardId());
            item.setSeqNo(seq);
            item.setTimeSpentSec(0);
            itemMapper.insert(item);
            vo.getItems().add(toItemVO(seq++, card));
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void answer(Long userId, Long sessionId, QuizAnswerDTO dto) {
        requireUser(userId);
        BizQuizSession session = requireOwnedSession(userId, sessionId);
        if (!BizQuizSession.STATUS_IN_PROGRESS.equals(session.getStatus())) {
            throw new BusinessException(AppMessages.QUIZ_SESSION_FINISHED);
        }
        if (dto == null || dto.getSeqNo() == null || dto.getResultStatus() == null) {
            throw new BusinessException(AppMessages.QUIZ_ANSWER_SEQ_INVALID);
        }
        BizQuizItem item = itemMapper.selectOne(Wrappers.<BizQuizItem>lambdaQuery()
                .eq(BizQuizItem::getSessionId, sessionId)
                .eq(BizQuizItem::getSeqNo, dto.getSeqNo())
                .last("LIMIT 1"));
        if (item == null) {
            throw new BusinessException(AppMessages.QUIZ_ANSWER_SEQ_INVALID);
        }
        item.setResultStatus(dto.getResultStatus());
        item.setTimeSpentSec(dto.getTimeSpentSec() == null ? 0 : dto.getTimeSpentSec());
        item.setAnsweredTime(LocalDateTime.now());
        itemMapper.updateById(item);
        refreshCounters(session);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuizReportVO finish(Long userId, Long sessionId, boolean syncToSm2) {
        requireUser(userId);
        BizQuizSession session = requireOwnedSession(userId, sessionId);
        boolean firstFinish = BizQuizSession.STATUS_IN_PROGRESS.equals(session.getStatus());
        if (firstFinish) {
            session.setStatus(BizQuizSession.STATUS_COMPLETED);
            session.setFinishTime(LocalDateTime.now());
        }
        List<ReportRow> rows = itemMapper.selectReportRows(sessionId);
        QuizReportVO report = SprintQuizGenerator.buildReport(session, rows);
        session.setAnsweredCount(report.getAnsweredCount());
        session.setCorrectCount(report.getCorrectCount());
        session.setFuzzyCount(report.getFuzzyCount());
        session.setWrongCount(report.getWrongCount());
        session.setScore(report.getScore());
        session.setTimeSpentSec(report.getTimeSpentSec());
        sessionMapper.updateById(session);
        report.setStartTime(session.getStartTime());
        report.setFinishTime(session.getFinishTime());
        if (syncToSm2 && firstFinish) {
            syncWrongCardsToSm2(userId, rows);
        }
        return report;
    }

    @Override
    public Page<QuizHistoryVO> history(Long userId, Integer pageNum, Integer pageSize) {
        requireUser(userId);
        return sessionMapper.selectHistory(new Page<QuizHistoryVO>(pageNum == null ? 1 : pageNum,
                pageSize == null ? 20 : Math.min(pageSize, 200)), userId);
    }

    @Override
    public QuizReportVO report(Long userId, Long sessionId) {
        requireUser(userId);
        BizQuizSession session = requireOwnedSession(userId, sessionId);
        return SprintQuizGenerator.buildReport(session, itemMapper.selectReportRows(sessionId));
    }

    private void refreshCounters(BizQuizSession session) {
        List<BizQuizItem> items = itemMapper.selectList(Wrappers.<BizQuizItem>lambdaQuery()
                .eq(BizQuizItem::getSessionId, session.getSessionId()));
        int answered = 0;
        int correct = 0;
        int fuzzy = 0;
        int wrong = 0;
        int spent = 0;
        if (!CollectionUtils.isEmpty(items)) {
            for (BizQuizItem item : items) {
                spent += item.getTimeSpentSec() == null ? 0 : item.getTimeSpentSec();
                if (item.getResultStatus() == null) {
                    continue;
                }
                answered++;
                if (item.getResultStatus() == 2) {
                    correct++;
                } else if (item.getResultStatus() == 1) {
                    fuzzy++;
                } else {
                    wrong++;
                }
            }
        }
        session.setAnsweredCount(answered);
        session.setCorrectCount(correct);
        session.setFuzzyCount(fuzzy);
        session.setWrongCount(wrong);
        session.setTimeSpentSec(spent);
        sessionMapper.updateById(session);
    }

    private void syncWrongCardsToSm2(Long userId, List<ReportRow> rows) {
        if (CollectionUtils.isEmpty(rows)) {
            return;
        }
        for (ReportRow row : rows) {
            if (row == null || row.getResultStatus() == null || row.getResultStatus() == 2
                    || row.getCardId() == null) {
                continue;
            }
            SimpleReviewDTO dto = new SimpleReviewDTO();
            dto.setUserId(userId);
            dto.setCardId(row.getCardId());
            dto.setStatus(row.getResultStatus());
            dto.setSource("quiz");
            learningService.submitSimpleReview(dto);
        }
    }

    private BizQuizSession requireOwnedSession(Long userId, Long sessionId) {
        BizQuizSession session = sessionId == null ? null : sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(AppMessages.QUIZ_SESSION_NOT_FOUND);
        }
        if (!userId.equals(session.getUserId())) {
            throw new BusinessException(AppMessages.QUIZ_NO_PERMISSION);
        }
        return session;
    }

    private QuizItemVO toItemVO(int seq, BizCard card) {
        QuizItemVO vo = new QuizItemVO();
        vo.setSeqNo(seq);
        vo.setCardId(card.getCardId());
        vo.setSubjectId(card.getSubjectId());
        vo.setChapterId(card.getChapterId());
        vo.setCardType(CardType.fromCode(card.getCardType()).getCode());
        vo.setFrontContent(card.getFrontContent());
        vo.setBackContent(card.getBackContent());
        return vo;
    }

    private void requireUser(Long userId) {
        com.card.learn.common.util.Preconditions.requireUser(userId);
    }
}
