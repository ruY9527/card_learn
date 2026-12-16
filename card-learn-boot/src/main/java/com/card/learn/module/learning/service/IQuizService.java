package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.dto.QuizAnswerDTO;
import com.card.learn.module.learning.model.dto.QuizStartDTO;
import com.card.learn.module.learning.model.vo.QuizHistoryVO;
import com.card.learn.module.learning.model.vo.QuizReportVO;
import com.card.learn.module.learning.model.vo.QuizStartVO;

/**
 * 考前冲刺快测服务
 */
public interface IQuizService {

    QuizStartVO start(Long userId, QuizStartDTO dto);

    void answer(Long userId, Long sessionId, QuizAnswerDTO dto);

    QuizReportVO finish(Long userId, Long sessionId, boolean syncToSm2);

    Page<QuizHistoryVO> history(Long userId, Integer pageNum, Integer pageSize);

    QuizReportVO report(Long userId, Long sessionId);
}
