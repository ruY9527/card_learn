package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamPaperStatus;
import com.card.learn.common.constant.QuestionType;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.mapper.BizExamPaperMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.dto.ExamPaperSaveDTO;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.service.IExamPaperService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 真题与模拟试卷管理服务实现（v2.0）
 */
@Service
@RequiredArgsConstructor
public class ExamPaperServiceImpl implements IExamPaperService {

    private final BizExamPaperMapper paperMapper;
    private final BizExamQuestionMapper questionMapper;

    @Override
    public List<ExamPaperVO> listPapers(Long subjectId, String status) {
        LambdaQueryWrapper<BizExamPaper> qw = new LambdaQueryWrapper<BizExamPaper>();
        if (subjectId != null) {
            qw.eq(BizExamPaper::getSubjectId, subjectId);
        }
        if (status != null && !status.trim().isEmpty()) {
            qw.eq(BizExamPaper::getStatus, status.trim().toUpperCase());
        }
        qw.orderByDesc(BizExamPaper::getExamYear).orderByDesc(BizExamPaper::getCreateTime);
        List<BizExamPaper> list = paperMapper.selectList(qw);
        List<ExamPaperVO> result = new ArrayList<ExamPaperVO>(list.size());
        for (BizExamPaper p : list) {
            result.add(toVO(p));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExamPaperVO createPaper(Long operatorId, ExamPaperSaveDTO dto) {
        if (dto == null || dto.getTitle() == null || dto.getTitle().trim().isEmpty()) {
            throw new BusinessException("试卷名称不能为空");
        }
        BizExamPaper paper = new BizExamPaper();
        paper.setSubjectId(dto.getSubjectId() == null ? 0L : dto.getSubjectId());
        paper.setTitle(dto.getTitle().trim());
        paper.setExamYear(dto.getExamYear());
        paper.setPaperType(dto.getPaperType() == null || dto.getPaperType().trim().isEmpty()
                ? "REAL_EXAM" : dto.getPaperType().trim().toUpperCase());
        paper.setDurationMinutes(dto.getDurationMinutes() == null ? 120 : Math.max(10, Math.min(360, dto.getDurationMinutes())));
        paper.setTotalScore(dto.getTotalScore() == null ? new BigDecimal("100.00") : dto.getTotalScore());
        paper.setQuestionCount(0);
        paper.setStatus(ExamPaperStatus.fromCode(dto.getStatus()).getCode());
        paper.setCreateBy(operatorId);
        paperMapper.insert(paper);
        return toVO(paper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExamPaperVO updatePaper(Long paperId, ExamPaperSaveDTO dto) {
        BizExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }
        if (dto != null) {
            if (dto.getTitle() != null && !dto.getTitle().trim().isEmpty()) {
                paper.setTitle(dto.getTitle().trim());
            }
            if (dto.getSubjectId() != null) {
                paper.setSubjectId(dto.getSubjectId());
            }
            if (dto.getExamYear() != null) {
                paper.setExamYear(dto.getExamYear());
            }
            if (dto.getPaperType() != null && !dto.getPaperType().trim().isEmpty()) {
                paper.setPaperType(dto.getPaperType().trim().toUpperCase());
            }
            if (dto.getDurationMinutes() != null) {
                paper.setDurationMinutes(Math.max(10, Math.min(360, dto.getDurationMinutes())));
            }
            if (dto.getTotalScore() != null) {
                paper.setTotalScore(dto.getTotalScore());
            }
            if (dto.getStatus() != null && !dto.getStatus().trim().isEmpty()) {
                paper.setStatus(ExamPaperStatus.fromCode(dto.getStatus()).getCode());
            }
            paperMapper.updateById(paper);
        }
        return toVO(paper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void archivePaper(Long paperId) {
        BizExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }
        paper.setStatus(ExamPaperStatus.ARCHIVED.getCode());
        paperMapper.updateById(paper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int addQuestions(Long paperId, List<ExamQuestionSaveDTO> questions) {
        BizExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }
        if (questions == null || questions.isEmpty()) {
            return 0;
        }
        int baseNo = paper.getQuestionCount() == null ? 0 : paper.getQuestionCount();
        int added = 0;
        BigDecimal totalScore = BigDecimal.ZERO;
        List<BizExamQuestion> existing = questionMapper.selectList(
                new LambdaQueryWrapper<BizExamQuestion>().eq(BizExamQuestion::getPaperId, paperId));
        for (BizExamQuestion eq : existing) {
            if (eq.getScore() != null) {
                totalScore = totalScore.add(eq.getScore());
            }
        }
        for (ExamQuestionSaveDTO dto : questions) {
            if (dto == null || dto.getStem() == null || dto.getStem().trim().isEmpty()) {
                continue;
            }
            if (dto.getAnswer() == null || dto.getAnswer().trim().isEmpty()) {
                throw new BusinessException("题目标准答案不能为空");
            }
            BizExamQuestion q = new BizExamQuestion();
            q.setPaperId(paperId);
            q.setSubjectId(dto.getSubjectId() == null ? paper.getSubjectId() : dto.getSubjectId());
            q.setChapterId(dto.getChapterId());
            q.setRelatedCardId(dto.getRelatedCardId());
            q.setQuestionNo(dto.getQuestionNo() == null ? baseNo + added + 1 : dto.getQuestionNo());
            q.setQuestionType(QuestionType.fromCode(dto.getQuestionType()).getCode());
            q.setStem(dto.getStem().trim());
            q.setOptionsJson(dto.getOptionsJson());
            q.setAnswer(dto.getAnswer().trim());
            q.setAnalysis(dto.getAnalysis());
            q.setScore(dto.getScore() == null ? new BigDecimal("2.00") : dto.getScore());
            q.setDifficultyLevel(dto.getDifficultyLevel() == null ? 3 : Math.max(1, Math.min(5, dto.getDifficultyLevel())));
            questionMapper.insert(q);
            totalScore = totalScore.add(q.getScore());
            added++;
        }
        paper.setQuestionCount(baseNo + added);
        if (totalScore.compareTo(BigDecimal.ZERO) > 0) {
            paper.setTotalScore(totalScore);
        }
        paperMapper.updateById(paper);
        return added;
    }

    @Override
    public List<BizExamQuestion> listQuestions(Long paperId) {
        BizExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }
        return questionMapper.selectList(new LambdaQueryWrapper<BizExamQuestion>()
                .eq(BizExamQuestion::getPaperId, paperId)
                .orderByAsc(BizExamQuestion::getQuestionNo)
                .orderByAsc(BizExamQuestion::getQuestionId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizExamQuestion updateQuestion(Long questionId, ExamQuestionSaveDTO dto) {
        BizExamQuestion q = questionMapper.selectById(questionId);
        if (q == null) {
            throw new BusinessException("题目不存在");
        }
        if (dto != null) {
            if (dto.getQuestionNo() != null) {
                q.setQuestionNo(dto.getQuestionNo());
            }
            if (dto.getQuestionType() != null && !dto.getQuestionType().trim().isEmpty()) {
                q.setQuestionType(QuestionType.fromCode(dto.getQuestionType()).getCode());
            }
            if (dto.getStem() != null && !dto.getStem().trim().isEmpty()) {
                q.setStem(dto.getStem().trim());
            }
            if (dto.getOptionsJson() != null) {
                q.setOptionsJson(dto.getOptionsJson());
            }
            if (dto.getAnswer() != null && !dto.getAnswer().trim().isEmpty()) {
                q.setAnswer(dto.getAnswer().trim());
            }
            if (dto.getAnalysis() != null) {
                q.setAnalysis(dto.getAnalysis());
            }
            if (dto.getScore() != null) {
                q.setScore(dto.getScore());
            }
            if (dto.getDifficultyLevel() != null) {
                q.setDifficultyLevel(Math.max(1, Math.min(5, dto.getDifficultyLevel())));
            }
            questionMapper.updateById(q);
            recalcPaperSummary(q.getPaperId());
        }
        return q;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteQuestion(Long questionId) {
        BizExamQuestion q = questionMapper.selectById(questionId);
        if (q == null) {
            throw new BusinessException("题目不存在");
        }
        Long paperId = q.getPaperId();
        questionMapper.deleteById(questionId);
        recalcPaperSummary(paperId);
    }

    private void recalcPaperSummary(Long paperId) {
        BizExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            return;
        }
        List<BizExamQuestion> all = questionMapper.selectList(new LambdaQueryWrapper<BizExamQuestion>()
                .eq(BizExamQuestion::getPaperId, paperId));
        BigDecimal total = BigDecimal.ZERO;
        for (BizExamQuestion item : all) {
            if (item.getScore() != null) {
                total = total.add(item.getScore());
            }
        }
        paper.setQuestionCount(all.size());
        paper.setTotalScore(total);
        paperMapper.updateById(paper);
    }

    public static ExamPaperVO toVO(BizExamPaper p) {
        ExamPaperVO vo = new ExamPaperVO();
        vo.setPaperId(p.getPaperId());
        vo.setSubjectId(p.getSubjectId());
        vo.setTitle(p.getTitle());
        vo.setExamYear(p.getExamYear());
        vo.setPaperType(p.getPaperType());
        vo.setDurationMinutes(p.getDurationMinutes());
        vo.setTotalScore(p.getTotalScore());
        vo.setQuestionCount(p.getQuestionCount());
        vo.setStatus(p.getStatus());
        vo.setCreateTime(p.getCreateTime());
        return vo;
    }
}
