package com.card.learn.module.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.question.converter.QuestionConverter;
import com.card.learn.module.question.mapper.BizQuestionAttemptMapper;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.mapper.BizUserQuestionStatMapper;
import com.card.learn.module.question.model.dto.QuestionAttemptDTO;
import com.card.learn.module.question.model.dto.QuestionStatUpdateDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionAttempt;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import com.card.learn.module.question.model.entity.BizUserQuestionStat;
import com.card.learn.module.question.model.vo.CardExamMetaVO;
import com.card.learn.module.question.model.vo.CardQuestionSummaryVO;
import com.card.learn.module.question.model.vo.QuestionAttemptResultVO;
import com.card.learn.module.question.model.vo.QuestionBankStatsVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionMistakeStatsVO;
import com.card.learn.module.question.model.vo.QuestionUserStatVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import com.card.learn.module.question.support.QuestionGradingSupport;
import com.card.learn.module.question.support.QuestionHydrationSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 学习端刷题闭环、判分与假会降级、错因与考频分析组件
 */
@Component
@RequiredArgsConstructor
public class QuestionDrillHelper {

    private final BizQuestionSourceMapper sourceMapper;
    private final BizQuestionMapper questionMapper;
    private final BizQuestionCardRelMapper cardRelMapper;
    private final BizQuestionAttemptMapper attemptMapper;
    private final BizUserQuestionStatMapper userStatMapper;
    private final QuestionConverter questionConverter;
    private final IBizCardService cardService;
    private final IBizUserProgressService userProgressService;
    private final QuestionHydrationSupport hydrationSupport;
    private final QuestionClosedLoopHelper closedLoopHelper;

    public CardQuestionSummaryVO getCardQuestions(Long cardId, Long userId) {
        List<BizQuestion> rawList = questionMapper.selectQuestionsByCardId(cardId);
        Map<Long, BizQuestion> dedup = new LinkedHashMap<Long, BizQuestion>();
        if (rawList != null) {
            for (BizQuestion q : rawList) {
                if (!dedup.containsKey(q.getQuestionId())) {
                    dedup.put(q.getQuestionId(), q);
                }
            }
        }
        List<QuestionVO> questions = hydrationSupport.hydrateQuestions(
                new ArrayList<BizQuestion>(dedup.values()), userId, false);

        int realExamCount = 0;
        TreeSet<Integer> yearSet = new TreeSet<Integer>(Collections.reverseOrder());
        int attemptedCount = 0;
        int wrongCount = 0;
        for (QuestionVO vo : questions) {
            if (vo.getSourceType() != null && QuestionHydrationSupport.REAL_EXAM_SOURCE_TYPES.contains(vo.getSourceType())) {
                realExamCount++;
                if (vo.getSourceYear() != null) {
                    yearSet.add(vo.getSourceYear());
                }
            }
            if (vo.getUserStat() != null && vo.getUserStat().getAttemptCount() != null
                    && vo.getUserStat().getAttemptCount() > 0) {
                attemptedCount++;
                if (Integer.valueOf(0).equals(vo.getUserStat().getLastIsCorrect())) {
                    wrongCount++;
                }
            }
        }

        CardQuestionSummaryVO summary = new CardQuestionSummaryVO();
        summary.setCardId(cardId);
        summary.setTotalCount(questions.size());
        summary.setRealExamCount(realExamCount);
        summary.setExamYears(new ArrayList<Integer>(yearSet));
        summary.setAttemptedCount(attemptedCount);
        summary.setWrongCount(wrongCount);
        summary.setQuestions(questions);
        return summary;
    }

    public List<QuestionCardLinkVO> getQuestionLinkedCards(Long questionId, Long userId) {
        if (questionMapper.selectById(questionId) == null) {
            throw new BusinessException("题目不存在");
        }
        List<BizQuestionCardRel> rels = cardRelMapper.selectByQuestionIds(Collections.singletonList(questionId), true);
        return hydrationSupport.hydrateCardLinks(rels, userId, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public QuestionAttemptResultVO submitAttempt(Long questionId, Long userId, QuestionAttemptDTO dto) {
        if (userId == null) {
            throw new BusinessException("请先登录后再提交作答");
        }
        BizQuestion question = questionMapper.selectById(questionId);
        if (question == null) {
            throw new BusinessException("题目不存在");
        }
        if (dto == null) {
            throw new BusinessException("作答参数不能为空");
        }

        boolean autoGraded = QuestionGradingSupport.isObjectiveType(question.getQuestionType());
        int isCorrect;
        if (autoGraded) {
            if (!StringUtils.hasText(dto.getUserAnswer())) {
                throw new BusinessException("请选择或填写你的答案");
            }
            isCorrect = QuestionGradingSupport.gradeAnswer(
                    question.getQuestionType(), question.getAnswer(), dto.getUserAnswer()) ? 1 : 0;
        } else {
            isCorrect = (dto.getSelfEvalCorrect() != null && dto.getSelfEvalCorrect() == 1) ? 1 : 0;
        }

        LocalDateTime now = LocalDateTime.now();
        BizQuestionAttempt attempt = new BizQuestionAttempt();
        attempt.setUserId(userId);
        attempt.setQuestionId(questionId);
        attempt.setSourceCardId(dto.getSourceCardId());
        attempt.setPracticeScene(StringUtils.hasText(dto.getPracticeScene())
                ? dto.getPracticeScene().trim().toUpperCase(Locale.ROOT) : "BANK_DRILL");
        attempt.setUserAnswer(dto.getUserAnswer() != null ? dto.getUserAnswer().trim() : "");
        attempt.setIsCorrect(isCorrect);
        attempt.setSpentSeconds(dto.getSpentSeconds() != null && dto.getSpentSeconds() >= 0 ? dto.getSpentSeconds() : 0);
        attempt.setMistakeReasonTag(StringUtils.hasText(dto.getMistakeReasonTag())
                ? dto.getMistakeReasonTag().trim().toUpperCase(Locale.ROOT) : null);
        attemptMapper.insert(attempt);

        int totalAttempts = (question.getAttemptCount() == null ? 0 : question.getAttemptCount()) + 1;
        int totalCorrect = (question.getCorrectCount() == null ? 0 : question.getCorrectCount()) + isCorrect;
        BigDecimal accuracy = BigDecimal.valueOf(totalCorrect)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalAttempts), 2, RoundingMode.HALF_UP);
        question.setAttemptCount(totalAttempts);
        question.setCorrectCount(totalCorrect);
        question.setAccuracyRate(accuracy);
        questionMapper.updateById(question);

        BizUserQuestionStat stat = upsertUserAttemptStat(userId, questionId, attempt, isCorrect, now);

        List<QuestionCardLinkVO> linkedCards = getQuestionLinkedCards(questionId, userId);
        List<Long> fakeMasteryCardIds = new ArrayList<Long>();
        List<String> fakeMasteryCardTitles = new ArrayList<String>();
        if (isCorrect == 0 && !linkedCards.isEmpty()) {
            for (QuestionCardLinkVO link : linkedCards) {
                if (Integer.valueOf(2).equals(link.getUserMasteryStatus()) && !fakeMasteryCardIds.contains(link.getCardId())) {
                    fakeMasteryCardIds.add(link.getCardId());
                    fakeMasteryCardTitles.add(link.getCardFront());
                }
            }
        }

        QuestionAttemptResultVO result = new QuestionAttemptResultVO();
        result.setAttemptId(attempt.getAttemptId());
        result.setQuestionId(questionId);
        result.setIsCorrect(isCorrect);
        result.setAutoGraded(autoGraded);
        result.setUserAnswer(attempt.getUserAnswer());
        result.setCorrectAnswer(question.getAnswer());
        result.setAnalysis(question.getAnalysis());
        result.setMistakeReasonTag(attempt.getMistakeReasonTag());
        result.setFakeMasteryWarning(!fakeMasteryCardIds.isEmpty());
        result.setFakeMasteryCardIds(fakeMasteryCardIds);
        result.setFakeMasteryCardTitles(fakeMasteryCardTitles);
        result.setLinkedCards(linkedCards);
        result.setUserStat(questionConverter.toUserStatVO(stat));
        if (closedLoopHelper != null) {
            closedLoopHelper.applyPostAttemptClosedLoop(
                    userId, question, dto, isCorrect, linkedCards, fakeMasteryCardIds, result);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public QuestionUserStatVO updateUserQuestionStat(Long questionId, Long userId, QuestionStatUpdateDTO dto) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        if (questionMapper.selectById(questionId) == null) {
            throw new BusinessException("题目不存在");
        }
        if (dto == null) {
            throw new BusinessException("更新参数不能为空");
        }
        BizUserQuestionStat stat = userStatMapper.selectOne(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .eq(BizUserQuestionStat::getQuestionId, questionId)
                .last("LIMIT 1"));
        if (stat == null) {
            stat = new BizUserQuestionStat();
            stat.setUserId(userId);
            stat.setQuestionId(questionId);
            stat.setAttemptCount(0);
            stat.setCorrectCount(0);
            stat.setWrongCount(0);
            stat.setFavorited(dto.getFavorited() != null && dto.getFavorited() == 1 ? 1 : 0);
            stat.setPersonalNote(dto.getPersonalNote());
            stat.setLastMistakeReason(dto.getLastMistakeReason());
            userStatMapper.insert(stat);
        } else {
            if (dto.getFavorited() != null) {
                stat.setFavorited(dto.getFavorited() == 1 ? 1 : 0);
            }
            if (dto.getPersonalNote() != null) {
                stat.setPersonalNote(dto.getPersonalNote().trim());
            }
            if (dto.getLastMistakeReason() != null) {
                stat.setLastMistakeReason(dto.getLastMistakeReason().trim().toUpperCase(Locale.ROOT));
            }
            userStatMapper.updateById(stat);
        }
        return questionConverter.toUserStatVO(stat);
    }

    public QuestionBankStatsVO getBankStats(Long userId) {
        Long totalQuestions = questionMapper.selectCount(new LambdaQueryWrapper<BizQuestion>());
        Long totalSources = sourceMapper.selectCount(new LambdaQueryWrapper<BizQuestionSource>());
        Long linkedQuestions = questionMapper.countLinkedQuestions();
        Long pendingRelCount = cardRelMapper.selectCount(new LambdaQueryWrapper<BizQuestionCardRel>()
                .eq(BizQuestionCardRel::getAuditStatus, "PENDING"));
        Long realExamQuestions = sourceMapper.countRealExamQuestions(null);

        long totalQ = totalQuestions == null ? 0L : totalQuestions;
        long linkedQ = linkedQuestions == null ? 0L : linkedQuestions;

        QuestionBankStatsVO vo = new QuestionBankStatsVO();
        vo.setTotalQuestions(totalQ);
        vo.setTotalSources(totalSources == null ? 0L : totalSources);
        vo.setLinkedQuestions(linkedQ);
        vo.setUnlinkedQuestions(Math.max(0L, totalQ - linkedQ));
        vo.setPendingRelCount(pendingRelCount == null ? 0L : pendingRelCount);
        vo.setRealExamQuestions(realExamQuestions == null ? 0L : realExamQuestions);

        if (userId != null) {
            Long attempted = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                    .eq(BizUserQuestionStat::getUserId, userId).gt(BizUserQuestionStat::getAttemptCount, 0));
            Long wrong = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                    .eq(BizUserQuestionStat::getUserId, userId).eq(BizUserQuestionStat::getLastIsCorrect, 0));
            Long fav = userStatMapper.selectCount(new LambdaQueryWrapper<BizUserQuestionStat>()
                    .eq(BizUserQuestionStat::getUserId, userId).eq(BizUserQuestionStat::getFavorited, 1));
            vo.setUserAttemptedCount(attempted == null ? 0L : attempted);
            vo.setUserWrongCount(wrong == null ? 0L : wrong);
            vo.setUserFavoritedCount(fav == null ? 0L : fav);
        } else {
            vo.setUserAttemptedCount(0L);
            vo.setUserWrongCount(0L);
            vo.setUserFavoritedCount(0L);
        }
        return vo;
    }

    public Map<Long, CardExamMetaVO> getCardExamMetaMap(List<Long> cardIds) {
        if (cardIds == null || cardIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = questionMapper.selectCardExamMetaRows(cardIds);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Set<Long>> cardTotalQs = new HashMap<Long, Set<Long>>();
        Map<Long, Set<Long>> cardRealExamQs = new HashMap<Long, Set<Long>>();
        Map<Long, TreeSet<Integer>> cardYears = new HashMap<Long, TreeSet<Integer>>();

        for (Map<String, Object> row : rows) {
            Object cidObj = row.get("cardId");
            Object qidObj = row.get("questionId");
            if (cidObj == null || qidObj == null) {
                continue;
            }
            Long cid = Long.valueOf(cidObj.toString());
            Long qid = Long.valueOf(qidObj.toString());
            String sourceType = row.get("sourceType") == null ? null : row.get("sourceType").toString();
            Integer examYear = row.get("examYear") == null ? null : Integer.valueOf(row.get("examYear").toString());

            cardTotalQs.computeIfAbsent(cid, k -> new HashSet<Long>()).add(qid);
            if (sourceType != null && QuestionHydrationSupport.REAL_EXAM_SOURCE_TYPES.contains(sourceType)) {
                cardRealExamQs.computeIfAbsent(cid, k -> new HashSet<Long>()).add(qid);
                if (examYear != null) {
                    cardYears.computeIfAbsent(cid, k -> new TreeSet<Integer>(Collections.reverseOrder())).add(examYear);
                }
            }
        }

        Map<Long, CardExamMetaVO> result = new HashMap<Long, CardExamMetaVO>();
        for (Map.Entry<Long, Set<Long>> entry : cardTotalQs.entrySet()) {
            Long cid = entry.getKey();
            CardExamMetaVO meta = new CardExamMetaVO();
            meta.setCardId(cid);
            meta.setTotalCount(entry.getValue().size());
            Set<Long> realSet = cardRealExamQs.get(cid);
            meta.setRealExamCount(realSet == null ? 0 : realSet.size());
            TreeSet<Integer> years = cardYears.get(cid);
            if (years != null && !years.isEmpty()) {
                meta.setExamYears(new ArrayList<Integer>(years));
                meta.setLatestExamYear(years.first());
            } else {
                meta.setExamYears(Collections.<Integer>emptyList());
            }
            result.put(cid, meta);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void demoteCardForReview(Long cardId, Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        if (cardId == null || cardService.getById(cardId) == null) {
            throw new BusinessException("知识卡片不存在");
        }
        BizUserProgress existing = userProgressService.getByUserIdAndCardId(userId, cardId);
        BizUserProgress progress = existing != null ? existing : new BizUserProgress();
        progress.setUserId(userId);
        progress.setCardId(cardId);
        progress.setStatus(0);
        progress.setLastQuality(1);
        progress.setFailStreak((existing != null && existing.getFailStreak() != null ? existing.getFailStreak() : 0) + 1);
        progress.setNextReviewTime(LocalDateTime.now());
        progress.setIntervalDays(1);
        userProgressService.updateProgress(progress);
    }

    public List<QuestionVO> getRelatedQuestions(Long questionId, Long userId, int limit) {
        BizQuestion current = questionMapper.selectById(questionId);
        if (current == null) {
            throw new BusinessException("题目不存在");
        }
        int safeLimit = limit <= 0 ? 5 : Math.min(limit, 15);
        LinkedHashMap<Long, BizQuestion> collected = new LinkedHashMap<Long, BizQuestion>();

        Long familyRootId = current.getParentQuestionId() != null ? current.getParentQuestionId() : current.getQuestionId();
        List<BizQuestion> family = questionMapper.selectList(new LambdaQueryWrapper<BizQuestion>()
                .eq(BizQuestion::getStatus, "0")
                .and(w -> w.eq(BizQuestion::getParentQuestionId, familyRootId).or().eq(BizQuestion::getQuestionId, familyRootId))
                .ne(BizQuestion::getQuestionId, questionId)
                .last("LIMIT " + safeLimit));
        if (family != null) {
            for (BizQuestion q : family) {
                collected.put(q.getQuestionId(), q);
            }
        }

        if (collected.size() < safeLimit) {
            List<BizQuestionCardRel> myRels = cardRelMapper.selectByQuestionIds(Collections.singletonList(questionId), true);
            Set<Long> targetCards = new LinkedHashSet<Long>();
            for (BizQuestionCardRel r : myRels) {
                if ("PRIMARY".equals(r.getRelationRole())) {
                    targetCards.add(r.getCardId());
                }
            }
            if (targetCards.isEmpty()) {
                for (BizQuestionCardRel r : myRels) {
                    targetCards.add(r.getCardId());
                }
            }
            for (Long cid : targetCards) {
                if (collected.size() >= safeLimit) {
                    break;
                }
                List<BizQuestion> sameCardQs = questionMapper.selectQuestionsByCardId(cid);
                if (sameCardQs != null) {
                    for (BizQuestion q : sameCardQs) {
                        if (!q.getQuestionId().equals(questionId) && !collected.containsKey(q.getQuestionId())) {
                            collected.put(q.getQuestionId(), q);
                            if (collected.size() >= safeLimit) {
                                break;
                            }
                        }
                    }
                }
            }
        }
        return hydrationSupport.hydrateQuestions(new ArrayList<BizQuestion>(collected.values()), userId, false);
    }

    public QuestionMistakeStatsVO getMistakeStats(Long userId) {
        QuestionMistakeStatsVO vo = new QuestionMistakeStatsVO();
        vo.setTotalWrong(0);
        vo.setByReason(Collections.<QuestionMistakeStatsVO.MistakeBucketVO>emptyList());
        vo.setBySubject(Collections.<QuestionMistakeStatsVO.MistakeBucketVO>emptyList());
        if (userId == null) {
            return vo;
        }
        List<BizUserQuestionStat> wrongStats = userStatMapper.selectList(
                new LambdaQueryWrapper<BizUserQuestionStat>()
                        .eq(BizUserQuestionStat::getUserId, userId)
                        .eq(BizUserQuestionStat::getLastIsCorrect, 0));
        if (wrongStats == null || wrongStats.isEmpty()) {
            return vo;
        }
        vo.setTotalWrong(wrongStats.size());

        Map<String, String> reasonLabels = buildReasonLabels();
        Map<String, Integer> reasonCounts = new LinkedHashMap<String, Integer>();
        for (String key : reasonLabels.keySet()) {
            reasonCounts.put(key, 0);
        }
        Set<Long> qIds = new HashSet<Long>();
        for (BizUserQuestionStat s : wrongStats) {
            qIds.add(s.getQuestionId());
            String r = StringUtils.hasText(s.getLastMistakeReason())
                    ? s.getLastMistakeReason().trim().toUpperCase(Locale.ROOT) : "UNCLASSIFIED";
            if (!reasonCounts.containsKey(r)) {
                r = "UNCLASSIFIED";
            }
            reasonCounts.put(r, reasonCounts.get(r) + 1);
        }

        List<QuestionMistakeStatsVO.MistakeBucketVO> byReason = new ArrayList<QuestionMistakeStatsVO.MistakeBucketVO>();
        for (Map.Entry<String, Integer> entry : reasonCounts.entrySet()) {
            if (entry.getValue() > 0) {
                byReason.add(makeBucket(entry.getKey(), reasonLabels.get(entry.getKey()), entry.getValue()));
            }
        }
        vo.setByReason(byReason);

        Map<Long, String> subjectMap = hydrationSupport.loadSubjectNameMap();
        List<BizQuestion> questions = questionMapper.selectBatchIds(qIds);
        Map<Long, Integer> subjectCounts = new HashMap<Long, Integer>();
        if (questions != null) {
            for (BizQuestion q : questions) {
                if (q.getSubjectId() != null) {
                    subjectCounts.put(q.getSubjectId(), subjectCounts.getOrDefault(q.getSubjectId(), 0) + 1);
                }
            }
        }
        List<QuestionMistakeStatsVO.MistakeBucketVO> bySubject = new ArrayList<QuestionMistakeStatsVO.MistakeBucketVO>();
        for (Map.Entry<Long, Integer> entry : subjectCounts.entrySet()) {
            bySubject.add(makeBucket(String.valueOf(entry.getKey()),
                    subjectMap.getOrDefault(entry.getKey(), "科目 #" + entry.getKey()), entry.getValue()));
        }
        Collections.sort(bySubject, new Comparator<QuestionMistakeStatsVO.MistakeBucketVO>() {
            @Override
            public int compare(QuestionMistakeStatsVO.MistakeBucketVO a, QuestionMistakeStatsVO.MistakeBucketVO b) {
                return Integer.compare(b.getCount(), a.getCount());
            }
        });
        vo.setBySubject(bySubject);
        return vo;
    }

    private BizUserQuestionStat upsertUserAttemptStat(Long userId, Long questionId,
                                                      BizQuestionAttempt attempt, int isCorrect, LocalDateTime now) {
        BizUserQuestionStat stat = userStatMapper.selectOne(new LambdaQueryWrapper<BizUserQuestionStat>()
                .eq(BizUserQuestionStat::getUserId, userId)
                .eq(BizUserQuestionStat::getQuestionId, questionId)
                .last("LIMIT 1"));
        if (stat == null) {
            stat = new BizUserQuestionStat();
            stat.setUserId(userId);
            stat.setQuestionId(questionId);
            stat.setAttemptCount(1);
            stat.setCorrectCount(isCorrect);
            stat.setWrongCount(isCorrect == 1 ? 0 : 1);
            stat.setFavorited(0);
            stat.setLastIsCorrect(isCorrect);
            stat.setLastUserAnswer(attempt.getUserAnswer());
            stat.setLastMistakeReason(attempt.getMistakeReasonTag());
            stat.setLastAttemptAt(now);
            if (isCorrect == 0) {
                stat.setNextRetryAt(now.plusDays(1));
            }
            userStatMapper.insert(stat);
        } else {
            stat.setAttemptCount((stat.getAttemptCount() == null ? 0 : stat.getAttemptCount()) + 1);
            stat.setCorrectCount((stat.getCorrectCount() == null ? 0 : stat.getCorrectCount()) + isCorrect);
            stat.setWrongCount((stat.getWrongCount() == null ? 0 : stat.getWrongCount()) + (isCorrect == 1 ? 0 : 1));
            stat.setLastIsCorrect(isCorrect);
            stat.setLastUserAnswer(attempt.getUserAnswer());
            if (attempt.getMistakeReasonTag() != null) {
                stat.setLastMistakeReason(attempt.getMistakeReasonTag());
            }
            stat.setLastAttemptAt(now);
            stat.setNextRetryAt(isCorrect == 0 ? now.plusDays(1) : null);
            userStatMapper.updateById(stat);
        }
        return stat;
    }

    private Map<String, String> buildReasonLabels() {
        Map<String, String> labels = new LinkedHashMap<String, String>();
        labels.put("CONCEPT_BLUR", "概念模糊");
        labels.put("TRAP_OPTION", "误入干扰项");
        labels.put("CALC_ERROR", "计算/推导失误");
        labels.put("FORGOT", "公式/细节遗忘");
        labels.put("CARELESS", "审题粗心");
        labels.put("UNCLASSIFIED", "未归类错因");
        return labels;
    }

    private QuestionMistakeStatsVO.MistakeBucketVO makeBucket(String key, String label, int count) {
        QuestionMistakeStatsVO.MistakeBucketVO b = new QuestionMistakeStatsVO.MistakeBucketVO();
        b.setKey(key);
        b.setLabel(label);
        b.setCount(count);
        return b;
    }
}
