package com.card.learn.module.question.service;

import com.card.learn.module.question.model.dto.QuestionAiGenerateDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.vo.GeneratedCardDraftVO;

import java.util.List;

/**
 * 「卡 ↔ 题」AI 双向内容生产服务（以卡出题 / 以题生卡，v7.3）
 */
public interface IQuestionAiBridgeService {

    /**
     * AI 以卡出题：基于指定知识卡片生成 1~3 道带选项、答案、解析的结构化题目；
     * persist=true 时自动落库并建立 PRIMARY 关联。
     */
    List<QuestionSaveDTO> generateQuestionsFromCard(Long userId, QuestionAiGenerateDTO dto);

    /**
     * AI 以题生卡：基于指定题目提炼高密度知识卡片；
     * persist=true 时自动写入 biz_card 并建立 PRIMARY 题卡关联。
     */
    GeneratedCardDraftVO generateCardFromQuestion(Long userId, boolean isAdmin, QuestionAiGenerateDTO dto);
}
