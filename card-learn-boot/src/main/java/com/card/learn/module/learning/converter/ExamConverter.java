package com.card.learn.module.learning.converter;

import com.card.learn.module.learning.model.dto.ExamPaperSaveDTO;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamAttemptSummaryVO;
import com.card.learn.module.learning.model.vo.ExamPaperImportPreviewVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamQuestionVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 真题模考模块对象转换器（MapStruct 编译期生成，严格区分考试中脱敏视图与交卷后解析视图）
 */
@Mapper(componentModel = "spring")
public interface ExamConverter {

    ExamConverter INSTANCE = Mappers.getMapper(ExamConverter.class);

    @Mapping(target = "attemptCount", ignore = true)
    @Mapping(target = "bestScore", ignore = true)
    ExamPaperVO toPaperVO(BizExamPaper entity);

    List<ExamPaperVO> toPaperVOList(List<BizExamPaper> entities);

    @Mapping(target = "paperTitle", source = "paperTitle")
    ExamAttemptSummaryVO toAttemptSummaryVO(BizExamAttempt attempt, String paperTitle);

    /** 进行中/安全题目视图：强制剥离标准答案、解析与判分结果，防止作弊泄露 */
    @Mapping(target = "questionId", source = "q.questionId")
    @Mapping(target = "answer", ignore = true)
    @Mapping(target = "analysis", ignore = true)
    @Mapping(target = "isCorrect", ignore = true)
    @Mapping(target = "scoreAwarded", ignore = true)
    @Mapping(target = "userAnswer", source = "ans.userAnswer")
    @Mapping(target = "convertedCardId", source = "ans.convertedCardId")
    ExamQuestionVO toSafeQuestionVO(BizExamQuestion q, BizExamAnswer ans);

    /** 交卷后完整诊断视图：包含标准答案、解析及判分明细 */
    @Mapping(target = "questionId", source = "q.questionId")
    @Mapping(target = "answer", source = "q.answer")
    @Mapping(target = "analysis", source = "q.analysis")
    @Mapping(target = "userAnswer", source = "ans.userAnswer")
    @Mapping(target = "convertedCardId", source = "ans.convertedCardId")
    @Mapping(target = "isCorrect", source = "ans.isCorrect")
    @Mapping(target = "scoreAwarded", source = "ans.scoreAwarded")
    ExamQuestionVO toFullQuestionVO(BizExamQuestion q, BizExamAnswer ans);

    @Mapping(target = "userAnswer", ignore = true)
    @Mapping(target = "convertedCardId", ignore = true)
    @Mapping(target = "isCorrect", ignore = true)
    @Mapping(target = "scoreAwarded", ignore = true)
    ExamQuestionVO toExportQuestionVO(BizExamQuestion q);

    List<ExamQuestionVO> toExportQuestionVOList(List<BizExamQuestion> questions);

    @Mapping(target = "status", source = "status")
    @Mapping(target = "totalScore", ignore = true)
    ExamPaperSaveDTO toPaperSaveDTO(ExamPaperImportPreviewVO.PaperMeta meta, String status);
}
