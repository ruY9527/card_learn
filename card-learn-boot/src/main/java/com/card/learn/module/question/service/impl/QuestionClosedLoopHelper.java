package com.card.learn.module.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.module.content.event.CardDeletedEvent;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.incentive.service.IIncentiveService;
import com.card.learn.module.incentive.service.StreakService;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.question.mapper.BizQuestionAttemptMapper;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.mapper.BizUserQuestionStatMapper;
import com.card.learn.module.question.model.dto.QuestionAttemptDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionAttempt;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import com.card.learn.module.question.model.entity.BizUserQuestionStat;
import com.card.learn.module.question.model.vo.CardQuestionNoteVO;
import com.card.learn.module.question.model.vo.ChapterQuestionSummaryVO;
import com.card.learn.module.question.model.vo.QuestionAttemptResultVO;
import com.card.learn.module.question.model.vo.QuestionBackupItemVO;
import com.card.learn.module.question.model.vo.QuestionBankHealthVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionPeriodMetricsVO;
import com.card.learn.module.question.model.vo.QuestionTodaySummaryVO;
import com.card.learn.module.question.support.QuestionHydrationSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 卡片 ↔ 题目深度闭环协作组件（v7.4）
 * <p>
 * 负责：选项级干扰卡/前置卡精准归因、答错自动降级/答对正向巩固、刷题打卡与 EXP 激励、
 * 学习首页今日刷题摘要、章节题库统计、卡片-题目笔记互通以及题库健康度巡检。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionClosedLoopHelper {

    private static final int EXP_QUESTION_CORRECT = 5;
    private static final int EXP_QUESTION_ATTEMPT = 2;

    private final BizQuestionMapper questionMapper;
    private final BizQuestionSourceMapper sourceMapper;
    private final BizQuestionCardRelMapper cardRelMapper;
    private final BizQuestionAttemptMapper attemptMapper;
    private final BizUserQuestionStatMapper userStatMapper;
    private final IBizCardService cardService;
    private final IBizUserProgressService userProgressService;
    private final IIncentiveService incentiveService;
    private final StreakService streakService;

    /**
     * 单题提交后的闭环增强：干扰项精准归因、前置补基卡、卡片进度双向联动、每日打卡与 EXP。
     */
    public void applyPostAttemptClosedLoop(
            Long userId,
            BizQuestion question,
            QuestionAttemptDTO dto,
            int isCorrect,
            List<QuestionCardLinkVO> linkedCards,
            List<Long> fakeMasteryCardIds,
            QuestionAttemptResultVO result) {

        List<QuestionCardLinkVO> matchedDistractors = new ArrayList<QuestionCardLinkVO>();
        List<QuestionCardLinkVO> prerequisites = new ArrayList<QuestionCardLinkVO>();
        Set<String> userChoiceSet = parseOptionKeys(dto != null ? dto.getUserAnswer() : null);

        if (linkedCards != null) {
            for (QuestionCardLinkVO link : linkedCards) {
                if ("PREREQUISITE".equalsIgnoreCase(link.getRelationRole())) {
                    prerequisites.add(link);
                }
                if (isCorrect == 0) {
                    boolean roleDistractor = "DISTRACTOR".equalsIgnoreCase(link.getRelationRole());
                    boolean optionMatched = StringUtils.hasText(link.getOptionKey())
                            && userChoiceSet.contains(link.getOptionKey().trim().toUpperCase(Locale.ROOT));
                    if (optionMatched || (roleDistractor && !StringUtils.hasText(link.getOptionKey()))) {
                        matchedDistractors.add(link);
                    }
                }
            }
        }
        result.setMatchedDistractorCards(matchedDistractors);
        result.setPrerequisiteCards(prerequisites);

        // 1. 答错且开启自动降级：立即将假会卡片降级为待巩固
        List<Long> autoDemoted = new ArrayList<Long>();
        if (isCorrect == 0 && dto != null && Boolean.TRUE.equals(dto.getAutoDemoteOnWrong())
                && fakeMasteryCardIds != null && !fakeMasteryCardIds.isEmpty()) {
            for (Long cid : fakeMasteryCardIds) {
                demoteCardProgressInternal(userId, cid);
                autoDemoted.add(cid);
            }
        }
        result.setAutoDemotedCardIds(autoDemoted);

        // 2. 答对时正向巩固关联主考点卡片（温和更新复习次数与时间，不越级跳状态）
        List<String> reinforcedTitles = new ArrayList<String>();
        if (isCorrect == 1 && linkedCards != null && !linkedCards.isEmpty()) {
            Set<Long> handledCards = new HashSet<Long>();
            for (QuestionCardLinkVO link : linkedCards) {
                if (!"PRIMARY".equalsIgnoreCase(link.getRelationRole()) || link.getCardId() == null) {
                    continue;
                }
                if (!handledCards.add(link.getCardId())) {
                    continue;
                }
                if (reinforceCardProgressInternal(userId, link.getCardId())) {
                    reinforcedTitles.add(StringUtils.hasText(link.getCardFront())
                            ? link.getCardFront() : ("卡片 #" + link.getCardId()));
                }
            }
        }
        result.setReinforcedCardTitles(reinforcedTitles);

        // 3. 联动每日学习打卡与幂等 EXP 激励（失败不阻塞主判分流程）
        int expAwarded = applyQuestionIncentiveSafely(userId, question.getQuestionId(), isCorrect);
        result.setExpAwarded(expAwarded);
    }

    /**
     * 学习首页今日刷题与待攻克错题摘要
     */
    public QuestionTodaySummaryVO getTodaySummary(Long userId) {
        QuestionTodaySummaryVO vo = new QuestionTodaySummaryVO();
        vo.setTodayAttemptCount(0L);
        vo.setTodayCorrectCount(0L);
        vo.setTotalWrongCount(0L);
        vo.setTotalFavoritedCount(0L);
        vo.setTotalAttemptedQuestions(0L);
        vo.setTodayAccuracyRate(0);
        if (userId == null) {
            return vo;
        }
        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        Long todayAttempts = attemptMapper.selectCount(new LambdaQueryWrapper<BizQuestionAttempt>()
                .eq(BizQuestionAttempt::getUserId, userId)
                .ge(BizQuestionAttempt::getCreateTime, startOfToday));
        Long todayCorrect = attemptMapper.selectCount(new LambdaQueryWrapper<BizQuestionAttempt>()
                .eq(BizQuestionAttempt::getUserId, userId)
                .eq(BizQuestionAttempt::getIsCorrect, 1)
                .ge(BizQuestionAttempt::getCreateTime, startOfToday));
        Long wrong = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .eq(BizUserQuestionStat::getLastIsCorrect, 0));
        Long fav = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .eq(BizUserQuestionStat::getFavorited, 1));
        Long attempted = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .gt(BizUserQuestionStat::getAttemptCount, 0));

        long attemptsVal = todayAttempts == null ? 0L : todayAttempts;
        long correctVal = todayCorrect == null ? 0L : todayCorrect;
        vo.setTodayAttemptCount(attemptsVal);
        vo.setTodayCorrectCount(correctVal);
        vo.setTotalWrongCount(wrong == null ? 0L : wrong);
        vo.setTotalFavoritedCount(fav == null ? 0L : fav);
        vo.setTotalAttemptedQuestions(attempted == null ? 0L : attempted);
        vo.setTodayAccuracyRate(attemptsVal > 0 ? (int) Math.round(correctVal * 100.0 / attemptsVal) : 0);
        return vo;
    }

    /**
     * 按章节聚合某科目的题库题量、真题数与用户刷题正确率
     */
    public List<ChapterQuestionSummaryVO> getChapterQuestionSummaries(Long subjectId, Long userId) {
        if (subjectId == null) {
            return Collections.emptyList();
        }
        List<BizQuestion> questions = questionMapper.selectList(new LambdaQueryWrapper<BizQuestion>()
                .eq(BizQuestion::getSubjectId, subjectId)
                .eq(BizQuestion::getStatus, "0")
                .isNotNull(BizQuestion::getChapterId));
        if (questions == null || questions.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> sourceIds = new HashSet<Long>();
        List<Long> qIds = new ArrayList<Long>(questions.size());
        for (BizQuestion q : questions) {
            qIds.add(q.getQuestionId());
            if (q.getSourceId() != null) {
                sourceIds.add(q.getSourceId());
            }
        }

        Map<Long, String> sourceTypeMap = new HashMap<Long, String>();
        if (!sourceIds.isEmpty()) {
            List<BizQuestionSource> srcs = sourceMapper.selectBatchIds(sourceIds);
            if (srcs != null) {
                for (BizQuestionSource s : srcs) {
                    sourceTypeMap.put(s.getSourceId(), s.getSourceType());
                }
            }
        }

        Map<Long, BizUserQuestionStat> statMap = new HashMap<Long, BizUserQuestionStat>();
        if (userId != null && !qIds.isEmpty()) {
            List<BizUserQuestionStat> stats = userStatMapper.selectList(new LambdaQueryWrapper<BizUserQuestionStat>()
                    .eq(BizUserQuestionStat::getUserId, userId)
                    .in(BizUserQuestionStat::getQuestionId, qIds));
            if (stats != null) {
                for (BizUserQuestionStat st : stats) {
                    statMap.put(st.getQuestionId(), st);
                }
            }
        }

        Map<Long, ChapterQuestionSummaryVO> chapterMap = new LinkedHashMap<Long, ChapterQuestionSummaryVO>();
        for (BizQuestion q : questions) {
            Long cid = q.getChapterId();
            ChapterQuestionSummaryVO item = chapterMap.get(cid);
            if (item == null) {
                item = new ChapterQuestionSummaryVO();
                item.setChapterId(cid);
                item.setTotalCount(0);
                item.setRealExamCount(0);
                item.setAttemptedCount(0);
                item.setCorrectCount(0);
                item.setWrongCount(0);
                item.setAccuracyRate(0);
                chapterMap.put(cid, item);
            }
            item.setTotalCount(item.getTotalCount() + 1);
            String sType = q.getSourceId() == null ? null : sourceTypeMap.get(q.getSourceId());
            if (sType != null && QuestionHydrationSupport.REAL_EXAM_SOURCE_TYPES.contains(sType)) {
                item.setRealExamCount(item.getRealExamCount() + 1);
            }
            BizUserQuestionStat st = statMap.get(q.getQuestionId());
            if (st != null && st.getAttemptCount() != null && st.getAttemptCount() > 0) {
                item.setAttemptedCount(item.getAttemptedCount() + 1);
                if (Integer.valueOf(1).equals(st.getLastIsCorrect())) {
                    item.setCorrectCount(item.getCorrectCount() + 1);
                } else if (Integer.valueOf(0).equals(st.getLastIsCorrect())) {
                    item.setWrongCount(item.getWrongCount() + 1);
                }
            }
        }

        List<ChapterQuestionSummaryVO> result = new ArrayList<ChapterQuestionSummaryVO>(chapterMap.values());
        for (ChapterQuestionSummaryVO item : result) {
            if (item.getAttemptedCount() > 0) {
                item.setAccuracyRate((int) Math.round(item.getCorrectCount() * 100.0 / item.getAttemptedCount()));
            }
        }
        return result;
    }

    /**
     * 卡片笔记抽屉 ↔ 题库解题心得互通：聚合返回该卡关联题目里用户写过的解题心得
     */
    public List<CardQuestionNoteVO> getCardQuestionNotesBridge(Long cardId, Long userId) {
        if (cardId == null || userId == null) {
            return Collections.emptyList();
        }
        List<BizQuestion> questions = questionMapper.selectQuestionsByCardId(cardId);
        if (questions == null || questions.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, BizQuestion> qMap = new LinkedHashMap<Long, BizQuestion>();
        Set<Long> sourceIds = new HashSet<Long>();
        for (BizQuestion q : questions) {
            qMap.put(q.getQuestionId(), q);
            if (q.getSourceId() != null) {
                sourceIds.add(q.getSourceId());
            }
        }
        List<BizUserQuestionStat> stats = userStatMapper.selectList(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .in(BizUserQuestionStat::getQuestionId, qMap.keySet()));
        if (stats == null || stats.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, BizQuestionSource> sourceMap = new HashMap<Long, BizQuestionSource>();
        if (!sourceIds.isEmpty()) {
            List<BizQuestionSource> srcs = sourceMapper.selectBatchIds(sourceIds);
            if (srcs != null) {
                for (BizQuestionSource s : srcs) {
                    sourceMap.put(s.getSourceId(), s);
                }
            }
        }
        List<CardQuestionNoteVO> result = new ArrayList<CardQuestionNoteVO>();
        for (BizUserQuestionStat st : stats) {
            if (!StringUtils.hasText(st.getPersonalNote())) {
                continue;
            }
            BizQuestion q = qMap.get(st.getQuestionId());
            if (q == null) {
                continue;
            }
            CardQuestionNoteVO vo = new CardQuestionNoteVO();
            vo.setQuestionId(q.getQuestionId());
            vo.setStemSummary(stripText(q.getStem(), 68));
            BizQuestionSource src = q.getSourceId() != null ? sourceMap.get(q.getSourceId()) : null;
            if (src != null) {
                vo.setSourceBadge(q.getSourceYear() != null ? (q.getSourceYear() + " " + src.getSourceName()) : src.getSourceName());
            } else {
                vo.setSourceBadge(q.getSourceYear() != null ? (q.getSourceYear() + " 年题目") : "统一题库");
            }
            vo.setLastIsCorrect(st.getLastIsCorrect());
            vo.setLastMistakeReason(st.getLastMistakeReason());
            vo.setPersonalNote(st.getPersonalNote());
            result.add(vo);
        }
        return result;
    }

    /**
     * 管理端题库健康度诊断（未关联卡片、缺失解析、孤儿关联）
     */
    public QuestionBankHealthVO getQuestionBankHealth() {
        Long total = questionMapper.selectCount(new LambdaQueryWrapper<BizQuestion>());
        Long linked = questionMapper.countLinkedQuestions();
        Long missingAnalysis = questionMapper.selectCount(new LambdaQueryWrapper<BizQuestion>()
                .and(w -> w.isNull(BizQuestion::getAnalysis).or().eq(BizQuestion::getAnalysis, "")));

        List<BizQuestionCardRel> allRels = cardRelMapper.selectList(new LambdaQueryWrapper<BizQuestionCardRel>());
        long orphanCount = countOrphanRels(allRels).size();

        long totalVal = total == null ? 0L : total;
        long linkedVal = linked == null ? 0L : linked;

        QuestionBankHealthVO vo = new QuestionBankHealthVO();
        vo.setTotalQuestions(totalVal);
        vo.setUnlinkedQuestions(Math.max(0L, totalVal - linkedVal));
        vo.setMissingAnalysisQuestions(missingAnalysis == null ? 0L : missingAnalysis);
        vo.setOrphanRelCount(orphanCount);
        return vo;
    }

    /**
     * 管理端一键清理指向已删除/不存在卡片的孤儿题卡关联
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanOrphanCardRelations() {
        List<BizQuestionCardRel> allRels = cardRelMapper.selectList(new LambdaQueryWrapper<BizQuestionCardRel>());
        List<Long> orphanRelIds = countOrphanRels(allRels);
        if (orphanRelIds.isEmpty()) {
            return 0;
        }
        return cardRelMapper.deleteBatchIds(orphanRelIds);
    }

    /**
     * 模考交卷错题/作答回流统一题库（通过 legacyExamQuestionId 桥接）
     */
    @Transactional(rollbackFor = Exception.class)
    public void syncExamAnswerToBank(Long userId, Long legacyExamQuestionId, String userAnswer, boolean isCorrect) {
        if (userId == null || legacyExamQuestionId == null) {
            return;
        }
        BizQuestion question = questionMapper.selectOne(new LambdaQueryWrapper<BizQuestion>()
                .eq(BizQuestion::getLegacyExamQuestionId, legacyExamQuestionId)
                .last("LIMIT 1"));
        if (question == null) {
            return;
        }
        int correctFlag = isCorrect ? 1 : 0;
        LocalDateTime now = LocalDateTime.now();

        BizQuestionAttempt attempt = new BizQuestionAttempt();
        attempt.setUserId(userId);
        attempt.setQuestionId(question.getQuestionId());
        attempt.setPracticeScene("EXAM_PAPER");
        attempt.setUserAnswer(userAnswer != null ? userAnswer.trim() : "");
        attempt.setIsCorrect(correctFlag);
        attempt.setSpentSeconds(0);
        attemptMapper.insert(attempt);

        int totalAttempts = (question.getAttemptCount() == null ? 0 : question.getAttemptCount()) + 1;
        int totalCorrect = (question.getCorrectCount() == null ? 0 : question.getCorrectCount()) + correctFlag;
        BigDecimal accuracy = BigDecimal.valueOf(totalCorrect)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalAttempts), 2, RoundingMode.HALF_UP);
        question.setAttemptCount(totalAttempts);
        question.setCorrectCount(totalCorrect);
        question.setAccuracyRate(accuracy);
        questionMapper.updateById(question);

        BizUserQuestionStat stat = userStatMapper.selectOne(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .eq(BizUserQuestionStat::getQuestionId, question.getQuestionId())
                .last("LIMIT 1"));
        if (stat == null) {
            stat = new BizUserQuestionStat();
            stat.setUserId(userId);
            stat.setQuestionId(question.getQuestionId());
            stat.setAttemptCount(1);
            stat.setCorrectCount(correctFlag);
            stat.setWrongCount(correctFlag == 1 ? 0 : 1);
            stat.setLastIsCorrect(correctFlag);
            stat.setLastAttemptAt(now);
            stat.setFavorited(0);
            userStatMapper.insert(stat);
        } else {
            stat.setAttemptCount((stat.getAttemptCount() == null ? 0 : stat.getAttemptCount()) + 1);
            stat.setCorrectCount((stat.getCorrectCount() == null ? 0 : stat.getCorrectCount()) + correctFlag);
            stat.setWrongCount((stat.getWrongCount() == null ? 0 : stat.getWrongCount()) + (correctFlag == 1 ? 0 : 1));
            stat.setLastIsCorrect(correctFlag);
            stat.setLastAttemptAt(now);
            userStatMapper.updateById(stat);
        }
    }

    /**
     * 统计指定时间窗口内的刷题指标（供学习周报/月报与备考就绪度使用）
     */
    public QuestionPeriodMetricsVO getPeriodMetrics(Long userId, LocalDateTime startTime, LocalDateTime endTime) {
        QuestionPeriodMetricsVO vo = new QuestionPeriodMetricsVO();
        vo.setAttemptCount(0);
        vo.setCorrectCount(0);
        vo.setWrongCount(0);
        vo.setAccuracyRate(0);
        if (userId == null) {
            return vo;
        }
        LambdaQueryWrapper<BizQuestionAttempt> baseQw = new LambdaQueryWrapper<BizQuestionAttempt>()
                .eq(BizQuestionAttempt::getUserId, userId);
        if (startTime != null) {
            baseQw.ge(BizQuestionAttempt::getCreateTime, startTime);
        }
        if (endTime != null) {
            baseQw.le(BizQuestionAttempt::getCreateTime, endTime);
        }
        Long total = attemptMapper.selectCount(baseQw);
        long totalVal = total == null ? 0L : total;
        if (totalVal <= 0L) {
            return vo;
        }
        LambdaQueryWrapper<BizQuestionAttempt> okQw = new LambdaQueryWrapper<BizQuestionAttempt>()
                .eq(BizQuestionAttempt::getUserId, userId)
                .eq(BizQuestionAttempt::getIsCorrect, 1);
        if (startTime != null) {
            okQw.ge(BizQuestionAttempt::getCreateTime, startTime);
        }
        if (endTime != null) {
            okQw.le(BizQuestionAttempt::getCreateTime, endTime);
        }
        Long ok = attemptMapper.selectCount(okQw);
        long okVal = ok == null ? 0L : ok;
        vo.setAttemptCount((int) totalVal);
        vo.setCorrectCount((int) okVal);
        vo.setWrongCount((int) Math.max(0L, totalVal - okVal));
        vo.setAccuracyRate((int) Math.round(okVal * 100.0 / totalVal));
        return vo;
    }

    /**
     * 导出用户刷题统计与解题心得（供个人记忆备份使用）
     */
    public List<QuestionBackupItemVO> exportUserQuestionStats(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        List<BizUserQuestionStat> stats = userStatMapper.selectList(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId));
        if (stats == null || stats.isEmpty()) {
            return Collections.emptyList();
        }
        List<QuestionBackupItemVO> items = new ArrayList<QuestionBackupItemVO>(stats.size());
        for (BizUserQuestionStat st : stats) {
            QuestionBackupItemVO item = new QuestionBackupItemVO();
            item.setQuestionId(st.getQuestionId());
            item.setAttemptCount(st.getAttemptCount());
            item.setCorrectCount(st.getCorrectCount());
            item.setWrongCount(st.getWrongCount());
            item.setLastIsCorrect(st.getLastIsCorrect());
            item.setFavorited(st.getFavorited());
            item.setLastMistakeReason(st.getLastMistakeReason());
            item.setPersonalNote(st.getPersonalNote());
            items.add(item);
        }
        return items;
    }

    /**
     * 监听知识卡删除事件，自动清理指向该卡片的孤儿题卡关联
     */
    @EventListener
    public void onCardDeleted(CardDeletedEvent event) {
        if (event == null || event.getCardId() == null) {
            return;
        }
        try {
            cardRelMapper.delete(new LambdaQueryWrapper<BizQuestionCardRel>()
                    .eq(BizQuestionCardRel::getCardId, event.getCardId()));
        } catch (Exception e) {
            log.warn("清理已删除卡片关联题卡记录失败 cardId={}: {}", event.getCardId(), e.getMessage());
        }
    }

    private List<Long> countOrphanRels(List<BizQuestionCardRel> rels) {
        if (rels == null || rels.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> cardIds = new HashSet<Long>();
        for (BizQuestionCardRel rel : rels) {
            if (rel.getCardId() != null) {
                cardIds.add(rel.getCardId());
            }
        }
        Set<Long> existingCardIds = new HashSet<Long>();
        if (!cardIds.isEmpty()) {
            List<BizCard> cards = cardService.listByIds(cardIds);
            if (cards != null) {
                for (BizCard c : cards) {
                    existingCardIds.add(c.getCardId());
                }
            }
        }
        List<Long> orphanIds = new ArrayList<Long>();
        for (BizQuestionCardRel rel : rels) {
            if (rel.getCardId() == null || !existingCardIds.contains(rel.getCardId())) {
                orphanIds.add(rel.getRelId());
            }
        }
        return orphanIds;
    }

    private void demoteCardProgressInternal(Long userId, Long cardId) {
        if (userId == null || cardId == null) {
            return;
        }
        BizUserProgress existing = userProgressService.getByUserIdAndCardId(userId, cardId);
        if (existing == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        existing.setStatus(1);
        existing.setNextReviewTime(now);
        existing.setLastReviewTime(now);
        existing.setFailStreak((existing.getFailStreak() == null ? 0 : existing.getFailStreak()) + 1);
        userProgressService.updateById(existing);
    }

    private boolean reinforceCardProgressInternal(Long userId, Long cardId) {
        BizUserProgress existing = userProgressService.getByUserIdAndCardId(userId, cardId);
        if (existing == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        existing.setLastReviewTime(now);
        existing.setRepetitions((existing.getRepetitions() == null ? 0 : existing.getRepetitions()) + 1);
        if (Integer.valueOf(2).equals(existing.getStatus())) {
            LocalDateTime minNext = now.plusDays(2);
            if (existing.getNextReviewTime() == null || existing.getNextReviewTime().isBefore(minNext)) {
                existing.setNextReviewTime(minNext);
            }
        }
        userProgressService.updateById(existing);
        return true;
    }

    private int applyQuestionIncentiveSafely(Long userId, Long questionId, int isCorrect) {
        if (userId == null || questionId == null) {
            return 0;
        }
        int awarded = 0;
        try {
            if (streakService != null) {
                streakService.recordStudy(userId);
            }
            if (incentiveService != null) {
                String sourceId = String.valueOf(questionId);
                if (isCorrect == 1) {
                    incentiveService.awardExpOnce(userId, EXP_QUESTION_CORRECT,
                            "QUESTION_CORRECT", sourceId, "刷题答对奖励");
                    awarded = EXP_QUESTION_CORRECT;
                } else {
                    incentiveService.awardExpOnce(userId, EXP_QUESTION_ATTEMPT,
                            "QUESTION_ATTEMPT", sourceId, "刷题练习奖励");
                    awarded = EXP_QUESTION_ATTEMPT;
                }
            }
        } catch (Exception e) {
            log.warn("刷题激励/打卡联动降级 userId={} questionId={}: {}", userId, questionId, e.getMessage());
        }
        return awarded;
    }

    private Set<String> parseOptionKeys(String userAnswer) {
        if (!StringUtils.hasText(userAnswer)) {
            return Collections.emptySet();
        }
        Set<String> keys = new HashSet<String>();
        String[] parts = userAnswer.split("[,\\s、]+");
        for (String p : parts) {
            if (StringUtils.hasText(p)) {
                keys.add(p.trim().toUpperCase(Locale.ROOT));
            }
        }
        return keys;
    }

    private String stripText(String text, int maxLen) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String clean = text.replaceAll("[#*`>$\\r\\n]+", " ").replaceAll("\\s+", " ").trim();
        return clean.length() > maxLen ? clean.substring(0, maxLen) + "…" : clean;
    }
}
