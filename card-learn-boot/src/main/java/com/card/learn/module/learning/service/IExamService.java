package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.ExamSaveAnswerDTO;
import com.card.learn.module.learning.model.dto.ExamToCardsDTO;
import com.card.learn.module.learning.model.vo.ExamAttemptSummaryVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamReportVO;
import com.card.learn.module.learning.model.vo.ExamStartVO;

import java.util.List;
import java.util.Map;

/**
 * 学习端真题模考与错题回流服务（v2.0）
 */
public interface IExamService {

    List<ExamPaperVO> listPublishedPapers(Long userId, Long subjectId);

    ExamStartVO startAttempt(Long userId, Long paperId);

    ExamStartVO resumeAttempt(Long userId, Long attemptId);

    void discardAttempt(Long userId, Long attemptId);

    List<ExamAttemptSummaryVO> listInProgress(Long userId);

    void saveAnswer(Long userId, Long attemptId, ExamSaveAnswerDTO dto);

    ExamReportVO submitAttempt(Long userId, Long attemptId);

    Map<String, Object> convertWrongToCards(Long userId, Long attemptId, ExamToCardsDTO dto);

    List<ExamAttemptSummaryVO> listHistory(Long userId);
}
