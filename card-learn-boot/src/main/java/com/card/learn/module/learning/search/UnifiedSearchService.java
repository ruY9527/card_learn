package com.card.learn.module.learning.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.ExamPaperStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.mapper.BizCardMapper;
import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.learning.mapper.BizExamPaperMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.UnifiedSearchVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 全局统一搜索服务（v3.5）
 * <p>
 * 仅使用 MyBatis-Plus 参数化 LIKE 查询，严禁 SQL 拼接；
 * 卡片仅返回已审核通过（auditStatus=1），真题仅返回已发布试卷（status=PUBLISHED）的题干，
 * 且查询字段与投影 VO 双重剥离 answer / analysis，防止答案泄露。
 */
@Service
@RequiredArgsConstructor
public class UnifiedSearchService {

    public static final int MIN_KEYWORD_LENGTH = 2;
    public static final int MAX_KEYWORD_LENGTH = 64;
    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 50;
    public static final int CARD_CAP = 8;
    public static final int CHAPTER_CAP = 5;
    public static final int QUESTION_CAP = 5;

    private final BizCardMapper cardMapper;
    private final BizChapterMapper chapterMapper;
    private final BizExamPaperMapper paperMapper;
    private final BizExamQuestionMapper questionMapper;

    /** 关键词归一化：空查询返回 null 走兜底，非空则校验 2-64 字符长度边界 */
    public static String normalizeKeyword(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String keyword = raw.trim();
        if (keyword.length() < MIN_KEYWORD_LENGTH || keyword.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException("搜索关键词长度需为 " + MIN_KEYWORD_LENGTH + "-" + MAX_KEYWORD_LENGTH + " 个字符");
        }
        return keyword;
    }

    public static int clampLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        return Math.max(1, Math.min(MAX_LIMIT, limit));
    }

    /** 单分组上限钳位：不超过硬上限，也不超过调用方 limit */
    public static int groupCap(Integer limit, int hardCap) {
        return Math.min(hardCap, clampLimit(limit));
    }

    public static UnifiedSearchVO emptyResult() {
        UnifiedSearchVO vo = new UnifiedSearchVO();
        vo.setKeyword("");
        return vo;
    }

    public UnifiedSearchVO search(String rawKeyword, Long subjectId, Integer limit) {
        String keyword = normalizeKeyword(rawKeyword);
        int safeLimit = clampLimit(limit);
        if (keyword == null) {
            return emptyResult();
        }
        UnifiedSearchVO vo = new UnifiedSearchVO();
        vo.setKeyword(keyword);
        vo.setCards(searchCards(keyword, subjectId, groupCap(safeLimit, CARD_CAP)));
        vo.setChapters(searchChapters(keyword, subjectId, groupCap(safeLimit, CHAPTER_CAP)));
        vo.setQuestions(searchQuestions(keyword, subjectId, groupCap(safeLimit, QUESTION_CAP)));
        return vo;
    }

    private List<UnifiedSearchVO.CardHit> searchCards(String keyword, Long subjectId, int cap) {
        if (cap <= 0) {
            return new ArrayList<UnifiedSearchVO.CardHit>();
        }
        LambdaQueryWrapper<BizCard> wrapper = new LambdaQueryWrapper<BizCard>()
                .select(BizCard::getCardId, BizCard::getSubjectId, BizCard::getChapterId,
                        BizCard::getCardType, BizCard::getFrontContent)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .eq(subjectId != null, BizCard::getSubjectId, subjectId)
                .and(w -> w.like(BizCard::getFrontContent, keyword).or().like(BizCard::getBackContent, keyword))
                .orderByAsc(BizCard::getCardId);
        return toCardHits(cardMapper.selectPage(new Page<BizCard>(1, cap), wrapper).getRecords(), cap);
    }

    private List<UnifiedSearchVO.ChapterHit> searchChapters(String keyword, Long subjectId, int cap) {
        if (cap <= 0) {
            return new ArrayList<UnifiedSearchVO.ChapterHit>();
        }
        LambdaQueryWrapper<BizChapter> wrapper = new LambdaQueryWrapper<BizChapter>()
                .select(BizChapter::getChapterId, BizChapter::getSubjectId,
                        BizChapter::getChapterName, BizChapter::getDescription)
                .eq(subjectId != null, BizChapter::getSubjectId, subjectId)
                .like(BizChapter::getChapterName, keyword)
                .orderByAsc(BizChapter::getOrderNum);
        return toChapterHits(chapterMapper.selectPage(new Page<BizChapter>(1, cap), wrapper).getRecords(), cap);
    }

    private List<UnifiedSearchVO.QuestionHit> searchQuestions(String keyword, Long subjectId, int cap) {
        if (cap <= 0) {
            return new ArrayList<UnifiedSearchVO.QuestionHit>();
        }
        LambdaQueryWrapper<BizExamPaper> paperWrapper = new LambdaQueryWrapper<BizExamPaper>()
                .select(BizExamPaper::getPaperId, BizExamPaper::getTitle)
                .eq(BizExamPaper::getStatus, ExamPaperStatus.PUBLISHED.getCode())
                .eq(subjectId != null, BizExamPaper::getSubjectId, subjectId);
        List<BizExamPaper> papers = paperMapper.selectList(paperWrapper);
        if (papers == null || papers.isEmpty()) {
            return new ArrayList<UnifiedSearchVO.QuestionHit>();
        }
        Map<Long, String> paperTitles = new HashMap<Long, String>();
        List<Long> paperIds = new ArrayList<Long>();
        for (BizExamPaper paper : papers) {
            if (paper.getPaperId() != null) {
                paperIds.add(paper.getPaperId());
                paperTitles.put(paper.getPaperId(), paper.getTitle());
            }
        }
        if (paperIds.isEmpty()) {
            return new ArrayList<UnifiedSearchVO.QuestionHit>();
        }
        LambdaQueryWrapper<BizExamQuestion> questionWrapper = new LambdaQueryWrapper<BizExamQuestion>()
                .select(BizExamQuestion::getQuestionId, BizExamQuestion::getPaperId,
                        BizExamQuestion::getSubjectId, BizExamQuestion::getQuestionType,
                        BizExamQuestion::getStem, BizExamQuestion::getQuestionNo)
                .in(BizExamQuestion::getPaperId, paperIds)
                .eq(subjectId != null, BizExamQuestion::getSubjectId, subjectId)
                .like(BizExamQuestion::getStem, keyword)
                .orderByAsc(BizExamQuestion::getPaperId, BizExamQuestion::getQuestionNo);
        return toSafeQuestionHits(
                questionMapper.selectPage(new Page<BizExamQuestion>(1, cap), questionWrapper).getRecords(),
                paperTitles, cap);
    }

    public static List<UnifiedSearchVO.CardHit> toCardHits(List<BizCard> cards, int cap) {
        List<UnifiedSearchVO.CardHit> hits = new ArrayList<UnifiedSearchVO.CardHit>();
        if (cards == null || cap <= 0) {
            return hits;
        }
        for (BizCard card : cards) {
            if (hits.size() >= cap) {
                break;
            }
            if (card == null || card.getCardId() == null) {
                continue;
            }
            UnifiedSearchVO.CardHit hit = new UnifiedSearchVO.CardHit();
            hit.setCardId(card.getCardId());
            hit.setSubjectId(card.getSubjectId());
            hit.setChapterId(card.getChapterId());
            hit.setCardType(card.getCardType());
            hit.setFrontContent(card.getFrontContent());
            hits.add(hit);
        }
        return hits;
    }

    public static List<UnifiedSearchVO.ChapterHit> toChapterHits(List<BizChapter> chapters, int cap) {
        List<UnifiedSearchVO.ChapterHit> hits = new ArrayList<UnifiedSearchVO.ChapterHit>();
        if (chapters == null || cap <= 0) {
            return hits;
        }
        for (BizChapter chapter : chapters) {
            if (hits.size() >= cap) {
                break;
            }
            if (chapter == null || chapter.getChapterId() == null) {
                continue;
            }
            UnifiedSearchVO.ChapterHit hit = new UnifiedSearchVO.ChapterHit();
            hit.setChapterId(chapter.getChapterId());
            hit.setSubjectId(chapter.getSubjectId());
            hit.setChapterName(chapter.getChapterName());
            hit.setDescription(chapter.getDescription());
            hits.add(hit);
        }
        return hits;
    }

    /** 真题投影：仅输出题干与试卷名，严格剥离 answer / analysis */
    public static List<UnifiedSearchVO.QuestionHit> toSafeQuestionHits(
            List<BizExamQuestion> questions, Map<Long, String> paperTitles, int cap) {
        List<UnifiedSearchVO.QuestionHit> hits = new ArrayList<UnifiedSearchVO.QuestionHit>();
        if (questions == null || cap <= 0) {
            return hits;
        }
        for (BizExamQuestion question : questions) {
            if (hits.size() >= cap) {
                break;
            }
            if (question == null || question.getQuestionId() == null) {
                continue;
            }
            UnifiedSearchVO.QuestionHit hit = new UnifiedSearchVO.QuestionHit();
            hit.setQuestionId(question.getQuestionId());
            hit.setPaperId(question.getPaperId());
            hit.setPaperTitle(question.getPaperId() == null ? null : paperTitles.get(question.getPaperId()));
            hit.setSubjectId(question.getSubjectId());
            hit.setQuestionType(question.getQuestionType());
            hit.setStem(question.getStem());
            hits.add(hit);
        }
        return hits;
    }
}
