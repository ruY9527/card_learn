package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.dto.CardStudyHistoryQueryDTO;
import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.learning.model.dto.MiniProgressDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.dto.StudiedCardQueryDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.system.service.ISysUserService;
import com.card.learn.module.learning.service.MiniLearningService;
import com.card.learn.common.util.IdParseUtil;
import com.card.learn.module.learning.model.vo.CardStudyHistoryVO;
import com.card.learn.module.learning.model.vo.StudiedCardVO;
import com.card.learn.module.learning.model.vo.StudyHistoryRecordVO;
import com.card.learn.module.learning.model.vo.SubjectStatsVO;
import com.card.learn.module.learning.model.vo.UserStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import com.card.learn.common.constant.StudyStatus;

/**
 * 小程序学习服务实现
 */
@Service
@RequiredArgsConstructor
public class MiniLearningServiceImpl implements MiniLearningService {

    private static final String AUDIT_APPROVED = "1";
    private static final int STATUS_MIXED = 1;
    private static final int STATUS_MASTERED = StudyStatus.MASTERED.getCode();
    private static final int GUEST_REVIEW_DAYS_MIXED = 3;
    private static final int GUEST_REVIEW_DAYS_MASTERED = 7;

    private final IBizCardService cardService;
    private final IBizSubjectService subjectService;
    private final IBizUserProgressService progressService;
    private final IBizStudyHistoryService studyHistoryService;
    private final ISysUserService userService;
    private final ILearningService learningService;

    @Override
    public SubjectStatsVO getSubjectStats(Long subjectId, String userId) {
        final Long parsedUserId = IdParseUtil.parseLongOrNull(userId);

        List<Long> cardIds = cardService.lambdaQuery()
                .eq(BizCard::getSubjectId, subjectId)
                .and(w -> w.eq(BizCard::getAuditStatus, AUDIT_APPROVED).or().isNull(BizCard::getAuditStatus))
                .list()
                .stream()
                .map(BizCard::getCardId)
                .collect(Collectors.toList());

        SubjectStatsVO stats = new SubjectStatsVO();
        if (cardIds.isEmpty()) {
            stats.setTotal(0L);
            stats.setLearned(0L);
            stats.setMastered(0L);
            stats.setReview(0L);
            return stats;
        }

        long learned = countProgress(parsedUserId, cardIds, null, STATUS_MIXED);
        long mastered = countProgress(parsedUserId, cardIds, STATUS_MASTERED, null);
        long review = countProgress(parsedUserId, cardIds, STATUS_MIXED, null);

        stats.setTotal((long) cardIds.size());
        stats.setLearned(learned);
        stats.setMastered(mastered);
        stats.setReview(review);
        return stats;
    }

    @Override
    public void updateProgress(MiniProgressDTO dto) {
        if (dto.getUserId() != null) {
            SimpleReviewDTO reviewDTO = new SimpleReviewDTO();
            reviewDTO.setUserId(dto.getUserId());
            reviewDTO.setCardId(dto.getCardId());
            reviewDTO.setStatus(dto.getStatus());
            reviewDTO.setSource(dto.getSource());
            learningService.submitSimpleReview(reviewDTO);
            return;
        }

        BizUserProgress progress = new BizUserProgress();
        progress.setCardId(dto.getCardId());
        progress.setUserId(dto.getUserId());
        progress.setStatus(dto.getStatus());
        progress.setUpdateTime(LocalDateTime.now());

        if (StudyStatus.isLearned(dto.getStatus())) {
            int days = dto.getStatus() == STATUS_MIXED ? GUEST_REVIEW_DAYS_MIXED : GUEST_REVIEW_DAYS_MASTERED;
            progress.setNextReviewTime(LocalDateTime.now().plusDays(days));
        }

        BizUserProgress existing = progressService.lambdaQuery()
                .eq(BizUserProgress::getCardId, dto.getCardId())
                .isNull(BizUserProgress::getUserId)
                .one();

        if (existing != null) {
            progress.setId(existing.getId());
            progressService.updateById(progress);
        } else {
            progressService.save(progress);
        }

        studyHistoryService.recordHistory(dto.getUserId(), dto.getCardId(), dto.getStatus(), dto.getSource());
    }

    @Override
    public UserStatsVO getUserStats(Long userId) {
        UserStatsVO stats = new UserStatsVO();
        stats.setLearned(progressService.lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .isNull(userId == null, BizUserProgress::getUserId)
                .ge(BizUserProgress::getStatus, 1)
                .count());
        stats.setMastered(progressService.lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .isNull(userId == null, BizUserProgress::getUserId)
                .eq(BizUserProgress::getStatus, STATUS_MASTERED)
                .count());
        stats.setReview(progressService.lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .isNull(userId == null, BizUserProgress::getUserId)
                .eq(BizUserProgress::getStatus, STATUS_MIXED)
                .count());
        return stats;
    }

    @Override
    public List<MiniCardDTO> listReviewCards(Long userId) {
        List<BizUserProgress> progressList = progressService.lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .isNull(userId == null, BizUserProgress::getUserId)
                .le(BizUserProgress::getNextReviewTime, LocalDateTime.now())
                .list();

        if (progressList.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> cardIds = progressList.stream()
                .map(BizUserProgress::getCardId)
                .collect(Collectors.toList());

        return cardService.listByIds(cardIds).stream().map(c -> {
            MiniCardDTO dto = new MiniCardDTO();
            dto.setCardId(c.getCardId());
            dto.setSubjectId(c.getSubjectId());
            dto.setFrontContent(c.getFrontContent());
            dto.setBackContent(c.getBackContent());
            dto.setDifficultyLevel(c.getDifficultyLevel());
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public Page<StudiedCardVO> pageStudiedCards(StudiedCardQueryDTO queryDTO) {
        final Long parsedUserId = IdParseUtil.parseLongOrNull(queryDTO.getUserId());

        List<Long> keywordCardIds = null;
        if (queryDTO.getKeyword() != null && !queryDTO.getKeyword().trim().isEmpty()) {
            keywordCardIds = cardService.lambdaQuery()
                    .like(BizCard::getFrontContent, queryDTO.getKeyword().trim())
                    .select(BizCard::getCardId)
                    .list().stream()
                    .map(BizCard::getCardId)
                    .collect(Collectors.toList());
            if (keywordCardIds.isEmpty()) {
                Page<StudiedCardVO> empty = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
                empty.setRecords(Collections.emptyList());
                empty.setTotal(0);
                return empty;
            }
        }

        Page<BizStudyHistory> page = studyHistoryService.lambdaQuery()
                .eq(parsedUserId != null, BizStudyHistory::getUserId, parsedUserId)
                .in(keywordCardIds != null, BizStudyHistory::getCardId, keywordCardIds)
                .select(BizStudyHistory::getUserId, BizStudyHistory::getCardId)
                .groupBy(BizStudyHistory::getUserId, BizStudyHistory::getCardId)
                .orderByDesc(BizStudyHistory::getCardId)
                .page(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()));

        List<BizStudyHistory> records = page.getRecords();
        Page<StudiedCardVO> result = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        result.setTotal(page.getTotal());

        if (records.isEmpty()) {
            result.setRecords(new ArrayList<>());
            return result;
        }

        List<Long> cardIds = records.stream()
                .map(BizStudyHistory::getCardId)
                .distinct()
                .collect(Collectors.toList());
        Set<Long> userIds = records.stream()
                .map(BizStudyHistory::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<BizCard> cards = cardService.listByIds(cardIds);
        Map<Long, BizCard> cardMap = cards.stream()
                .collect(Collectors.toMap(BizCard::getCardId, c -> c));

        Set<Long> subjectIds = cards.stream()
                .map(BizCard::getSubjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> subjectNameMap = new HashMap<>();
        if (!subjectIds.isEmpty()) {
            List<BizSubject> subjects = subjectService.listByIds(subjectIds);
            subjectNameMap = subjects.stream()
                    .collect(Collectors.toMap(BizSubject::getSubjectId, BizSubject::getSubjectName));
        }

        Map<Long, String> nicknameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<SysUser> users = userService.listByIds(userIds);
            users.forEach(u -> nicknameMap.put(u.getUserId(),
                    u.getNickname() != null ? u.getNickname() : u.getUsername()));
        }

        Map<String, Integer> countMap = buildStudyCountMap(cardIds);
        Map<String, BizStudyHistory> lastRecordMap = buildLastRecordMap(cardIds);

        List<StudiedCardVO> voList = new ArrayList<>();
        for (BizStudyHistory record : records) {
            Long cardId = record.getCardId();
            Long uid = record.getUserId();
            BizCard card = cardMap.get(cardId);
            if (card == null) {
                continue;
            }
            String key = historyKey(uid, cardId);
            BizStudyHistory lastRecord = uid == null ? null : lastRecordMap.get(key);

            StudiedCardVO vo = new StudiedCardVO();
            vo.setUserId(uid);
            vo.setNickname(nicknameMap.get(uid));
            vo.setCardId(cardId);
            vo.setSubjectId(card.getSubjectId());
            vo.setSubjectName(subjectNameMap.get(card.getSubjectId()));
            vo.setFrontContent(card.getFrontContent());
            vo.setDifficultyLevel(card.getDifficultyLevel());
            Integer count = uid == null ? null : countMap.get(key);
            vo.setStudyCount(count == null ? 0L : count.longValue());
            vo.setLastStudyTime(lastRecord != null ? lastRecord.getCreateTime() : null);
            vo.setLastStatus(lastRecord != null ? lastRecord.getStatus() : null);
            voList.add(vo);
        }
        result.setRecords(voList);
        return result;
    }

    @Override
    public CardStudyHistoryVO getCardStudyHistory(Long cardId, CardStudyHistoryQueryDTO queryDTO) {
        final Long parsedUserId = IdParseUtil.parseLongOrNull(queryDTO.getUserId());

        Page<BizStudyHistory> page = studyHistoryService.lambdaQuery()
                .eq(BizStudyHistory::getCardId, cardId)
                .eq(parsedUserId != null, BizStudyHistory::getUserId, parsedUserId)
                .orderByDesc(BizStudyHistory::getCreateTime)
                .page(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()));

        BizCard card = cardService.getById(cardId);

        Set<Long> userIds = page.getRecords().stream()
                .map(BizStudyHistory::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> nicknameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<SysUser> users = userService.listByIds(userIds);
            users.forEach(u -> nicknameMap.put(u.getUserId(),
                    u.getNickname() != null ? u.getNickname() : u.getUsername()));
        }

        List<StudyHistoryRecordVO> enrichedRecords = page.getRecords().stream().map(h -> {
            StudyHistoryRecordVO vo = new StudyHistoryRecordVO();
            vo.setId(h.getId());
            vo.setUserId(h.getUserId());
            vo.setNickname(nicknameMap.get(h.getUserId()));
            vo.setCardId(h.getCardId());
            vo.setStatus(h.getStatus());
            vo.setCreateTime(h.getCreateTime());
            return vo;
        }).collect(Collectors.toList());

        CardStudyHistoryVO vo = new CardStudyHistoryVO();
        vo.setCardId(cardId);
        vo.setFrontContent(card != null ? card.getFrontContent() : "");
        vo.setRecords(enrichedRecords);
        vo.setTotal(page.getTotal());
        return vo;
    }

    /**
     * 统计指定用户（或游客）在卡片集合内的进度数量
     *
     * @param parsedUserId  用户ID，null 表示游客
     * @param cardIds       卡片ID集合
     * @param eqStatus      精确状态，null 表示不限制
     * @param geStatus      最小状态，null 表示不限制
     */
    private long countProgress(Long parsedUserId, List<Long> cardIds, Integer eqStatus, Integer geStatus) {
        return progressService.lambdaQuery()
                .eq(parsedUserId != null, BizUserProgress::getUserId, parsedUserId)
                .isNull(parsedUserId == null, BizUserProgress::getUserId)
                .in(BizUserProgress::getCardId, cardIds)
                .eq(eqStatus != null, BizUserProgress::getStatus, eqStatus)
                .ge(geStatus != null, BizUserProgress::getStatus, geStatus)
                .count();
    }

    /**
     * 批量统计（用户+卡片）学习次数，避免逐条 count 造成 N+1
     */
    private Map<String, Integer> buildStudyCountMap(List<Long> cardIds) {
        Map<String, Integer> countMap = new HashMap<>();
        if (cardIds.isEmpty()) {
            return countMap;
        }
        List<BizStudyHistory> histories = studyHistoryService.lambdaQuery()
                .in(BizStudyHistory::getCardId, cardIds)
                .select(BizStudyHistory::getUserId, BizStudyHistory::getCardId)
                .list();
        for (BizStudyHistory history : histories) {
            String key = historyKey(history.getUserId(), history.getCardId());
            Integer current = countMap.get(key);
            countMap.put(key, current == null ? 1 : current + 1);
        }
        return countMap;
    }

    /**
     * 批量查询（用户+卡片）最近一条学习记录，避免逐条查询造成 N+1
     */
    private Map<String, BizStudyHistory> buildLastRecordMap(List<Long> cardIds) {
        Map<String, BizStudyHistory> lastRecordMap = new HashMap<>();
        if (cardIds.isEmpty()) {
            return lastRecordMap;
        }
        List<BizStudyHistory> histories = studyHistoryService.lambdaQuery()
                .in(BizStudyHistory::getCardId, cardIds)
                .orderByDesc(BizStudyHistory::getCreateTime)
                .list();
        for (BizStudyHistory history : histories) {
            String key = historyKey(history.getUserId(), history.getCardId());
            if (!lastRecordMap.containsKey(key)) {
                lastRecordMap.put(key, history);
            }
        }
        return lastRecordMap;
    }

    /**
     * 构建（用户+卡片）组合键
     */
    private String historyKey(Long userId, Long cardId) {
        return userId + ":" + cardId;
    }
}
