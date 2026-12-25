package com.card.learn.module.learning.exam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.constant.ExamPaperStatus;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamPaperMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamAttemptSummaryVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamQuestionVO;
import com.card.learn.module.learning.service.impl.ExamPaperServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.card.learn.common.util.Preconditions.requireUser;

/**
 * 真题模考查询辅助组件（v4.0）：承载试卷列表统计、历史列表与题目 VO 组装。
 */
@Component
@RequiredArgsConstructor
public class ExamQuerySupport {

    private final BizExamPaperMapper paperMapper;

    private final BizExamAttemptMapper attemptMapper;

    /** 已发布试卷列表 + 本人最高分/作答次数统计 */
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

    /** 本人模考历史列表（按开考时间倒序，附带试卷标题） */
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

    /** 组装单题 VO，交卷后方才包含标准答案与解析 */
    public static ExamQuestionVO toQuestionVO(BizExamQuestion q, BizExamAnswer ans, boolean includeAnswers) {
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
