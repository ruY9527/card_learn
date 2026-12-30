package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.ExamPaperSaveDTO;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamPaperVO;

import java.util.List;

/**
 * 真题与模拟试卷管理服务（v2.0 / v6.8 单题精细化维护）
 */
public interface IExamPaperService {

    List<ExamPaperVO> listPapers(Long subjectId, String status);

    ExamPaperVO createPaper(Long operatorId, ExamPaperSaveDTO dto);

    ExamPaperVO updatePaper(Long paperId, ExamPaperSaveDTO dto);

    void archivePaper(Long paperId);

    int addQuestions(Long paperId, List<ExamQuestionSaveDTO> questions);

    List<BizExamQuestion> listQuestions(Long paperId);

    BizExamQuestion updateQuestion(Long questionId, ExamQuestionSaveDTO dto);

    void deleteQuestion(Long questionId);
}
