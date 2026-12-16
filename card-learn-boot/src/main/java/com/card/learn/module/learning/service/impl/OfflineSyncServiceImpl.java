package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.DateTimeParseUtil;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.vo.ChapterTreeVO;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizChapterService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.mapper.BizOfflineSyncLogMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.dto.OfflineReviewEventDTO;
import com.card.learn.module.learning.model.dto.OfflineSyncPushDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.entity.BizOfflineSyncLog;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.OfflineSyncPackVO;
import com.card.learn.module.learning.model.vo.OfflineSyncPushResultVO;
import com.card.learn.module.learning.model.vo.OfflineSyncStatusVO;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.learning.service.IOfflineSyncService;
import com.card.learn.module.learning.service.IUserDeckService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 离线增量同步服务实现（v1.8 Phase 1）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OfflineSyncServiceImpl implements IOfflineSyncService {

    public static final int MAX_PACK_CARDS = 2000;
    public static final int MAX_PUSH_BATCH = 200;
    private static final int MAX_FUTURE_SKEW_MINUTES = 10;
    private static final int MAX_PAST_DAYS = 90;

    private final IBizCardService cardService;
    private final IBizSubjectService subjectService;
    private final IBizChapterService chapterService;
    private final IUserDeckService userDeckService;
    private final ILearningService learningService;
    private final BizUserProgressMapper progressMapper;
    private final BizOfflineSyncLogMapper syncLogMapper;

    /**
     * 时钟偏移钳位：超过当前+10分钟或早于90天前则钳位至合理范围
     */
    public static LocalDateTime clampReviewedAt(LocalDateTime candidate, LocalDateTime serverNow) {
        LocalDateTime now = serverNow == null ? LocalDateTime.now() : serverNow;
        if (candidate == null) {
            return now;
        }
        LocalDateTime maxAllowed = now.plusMinutes(MAX_FUTURE_SKEW_MINUTES);
        if (candidate.isAfter(maxAllowed)) {
            return now;
        }
        LocalDateTime minAllowed = now.minusDays(MAX_PAST_DAYS);
        if (candidate.isBefore(minAllowed)) {
            return minAllowed;
        }
        return candidate;
    }

    /**
     * 将 SM-2 quality (0-5) 映射为简化掌握状态 (0不熟 / 1模糊 / 2掌握)
     */
    public static int resolveStatus(Integer status, Integer quality) {
        if (status != null && status >= 0 && status <= 2) {
            return status;
        }
        if (quality == null || quality < 3) {
            return 0;
        }
        if (quality == 3) {
            return 1;
        }
        return 2;
    }

    @Override
    public OfflineSyncPackVO pullPack(Long userId, Long subjectId, Long deckId, String updatedAfter) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        LocalDateTime since = parseUpdatedAfter(updatedAfter);
        LocalDateTime serverNow = LocalDateTime.now();

        Set<Long> deckCardIds = null;
        if (deckId != null) {
            List<DeckCardVO> deckCards = userDeckService.listCards(userId, deckId);
            deckCardIds = new HashSet<Long>();
            for (DeckCardVO dc : deckCards) {
                if (dc.getCardId() != null) {
                    deckCardIds.add(dc.getCardId());
                }
            }
        }

        OfflineSyncPackVO pack = new OfflineSyncPackVO();
        pack.setServerSyncTime(serverNow);
        pack.setFullSync(since == null);

        if (subjectId != null) {
            List<ChapterTreeVO> tree = chapterService.tree(subjectId, null);
            flattenChapters(tree, pack.getChapters());
        }

        if (deckCardIds != null && deckCardIds.isEmpty()) {
            return pack;
        }

        List<BizCard> cards = cardService.lambdaQuery()
                .eq(subjectId != null, BizCard::getSubjectId, subjectId)
                .in(deckCardIds != null, BizCard::getCardId, deckCardIds)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .gt(since != null, BizCard::getUpdateTime, since)
                .orderByAsc(BizCard::getCardId)
                .last("LIMIT " + MAX_PACK_CARDS)
                .list();

        Set<Long> cardIds = new HashSet<Long>();
        for (BizCard card : cards) {
            cardIds.add(card.getCardId());
            OfflineSyncPackVO.OfflineCardItem item = new OfflineSyncPackVO.OfflineCardItem();
            item.setCardId(card.getCardId());
            item.setSubjectId(card.getSubjectId());
            item.setChapterId(card.getChapterId());
            item.setCardType(card.getCardType() == null ? "QA" : card.getCardType());
            item.setFrontContent(card.getFrontContent());
            item.setBackContent(card.getBackContent());
            item.setDifficultyLevel(card.getDifficultyLevel() == null ? 3 : card.getDifficultyLevel());
            item.setUpdateTime(card.getUpdateTime());
            pack.getCards().add(item);
        }

        if (!cardIds.isEmpty()) {
            List<BizUserProgress> progresses = progressMapper.selectList(
                    new LambdaQueryWrapper<BizUserProgress>()
                            .eq(BizUserProgress::getUserId, userId)
                            .in(BizUserProgress::getCardId, cardIds));
            for (BizUserProgress p : progresses) {
                pack.getProgressList().add(toProgressItem(p));
            }
        }
        return pack;
    }

    @Override
    public OfflineSyncPushResultVO pushEvents(Long userId, OfflineSyncPushDTO dto) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        LocalDateTime serverNow = LocalDateTime.now();
        OfflineSyncPushResultVO result = new OfflineSyncPushResultVO();
        result.setServerSyncTime(serverNow);

        if (dto == null || dto.getEvents() == null || dto.getEvents().isEmpty()) {
            return result;
        }
        if (dto.getEvents().size() > MAX_PUSH_BATCH) {
            throw new BusinessException("单批离线同步事件最多支持 " + MAX_PUSH_BATCH + " 条");
        }

        List<OfflineReviewEventDTO> sorted = new ArrayList<OfflineReviewEventDTO>(dto.getEvents());
        Collections.sort(sorted, new Comparator<OfflineReviewEventDTO>() {
            @Override
            public int compare(OfflineReviewEventDTO a, OfflineReviewEventDTO b) {
                String ta = a.getReviewedAt() == null ? "" : a.getReviewedAt();
                String tb = b.getReviewedAt() == null ? "" : b.getReviewedAt();
                return ta.compareTo(tb);
            }
        });

        Set<Long> touchedCardIds = new HashSet<Long>();
        for (OfflineReviewEventDTO event : sorted) {
            String eventId = event.getClientEventId() == null ? "" : event.getClientEventId().trim();
            if (eventId.isEmpty() || event.getCardId() == null
                    || event.getQuality() == null || event.getQuality() < 0 || event.getQuality() > 5) {
                result.setFailedCount(result.getFailedCount() + 1);
                result.getFailedEventIds().add(eventId.isEmpty() ? "INVALID_EVENT" : eventId);
                continue;
            }

            Long dupCount = syncLogMapper.selectCount(new LambdaQueryWrapper<BizOfflineSyncLog>()
                    .eq(BizOfflineSyncLog::getUserId, userId)
                    .eq(BizOfflineSyncLog::getClientEventId, eventId));
            if (dupCount != null && dupCount > 0) {
                result.setDuplicateSkipped(result.getDuplicateSkipped() + 1);
                continue;
            }

            BizCard card = cardService.getById(event.getCardId());
            if (card == null) {
                result.setFailedCount(result.getFailedCount() + 1);
                result.getFailedEventIds().add(eventId);
                continue;
            }

            LocalDateTime reviewedAt = clampReviewedAt(parseUpdatedAfter(event.getReviewedAt()), serverNow);
            BizOfflineSyncLog logEntity = new BizOfflineSyncLog();
            logEntity.setUserId(userId);
            logEntity.setClientEventId(eventId);
            logEntity.setCardId(event.getCardId());
            logEntity.setQuality(event.getQuality());
            logEntity.setReviewedAt(reviewedAt);
            logEntity.setSyncedAt(serverNow);
            try {
                syncLogMapper.insert(logEntity);
            } catch (DuplicateKeyException dupEx) {
                result.setDuplicateSkipped(result.getDuplicateSkipped() + 1);
                continue;
            }

            try {
                SimpleReviewDTO reviewDTO = new SimpleReviewDTO();
                reviewDTO.setUserId(userId);
                reviewDTO.setCardId(event.getCardId());
                reviewDTO.setStatus(resolveStatus(event.getStatus(), event.getQuality()));
                reviewDTO.setSource("offline_sync");
                learningService.submitSimpleReview(reviewDTO);
                touchedCardIds.add(event.getCardId());
                result.setAccepted(result.getAccepted() + 1);
            } catch (Exception ex) {
                log.warn("离线事件回放失败 userId={} eventId={}: {}", userId, eventId, ex.getMessage());
                result.setFailedCount(result.getFailedCount() + 1);
                result.getFailedEventIds().add(eventId);
            }
        }

        if (!touchedCardIds.isEmpty()) {
            List<BizUserProgress> updated = progressMapper.selectList(
                    new LambdaQueryWrapper<BizUserProgress>()
                            .eq(BizUserProgress::getUserId, userId)
                            .in(BizUserProgress::getCardId, touchedCardIds));
            for (BizUserProgress p : updated) {
                result.getLatestProgressList().add(toProgressItem(p));
            }
        }
        return result;
    }

    @Override
    public OfflineSyncStatusVO getStatus(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        OfflineSyncStatusVO vo = new OfflineSyncStatusVO();
        Long total = syncLogMapper.selectCount(new LambdaQueryWrapper<BizOfflineSyncLog>()
                .eq(BizOfflineSyncLog::getUserId, userId));
        vo.setTotalSyncedCount(total == null ? 0L : total);

        List<BizOfflineSyncLog> latest = syncLogMapper.selectList(
                new LambdaQueryWrapper<BizOfflineSyncLog>()
                        .eq(BizOfflineSyncLog::getUserId, userId)
                        .orderByDesc(BizOfflineSyncLog::getSyncedAt)
                        .last("LIMIT 1"));
        if (!latest.isEmpty()) {
            vo.setLastSyncedAt(latest.get(0).getSyncedAt());
        }

        List<BizSubject> subjects = subjectService.list();
        for (BizSubject s : subjects) {
            Long cnt = cardService.lambdaQuery()
                    .eq(BizCard::getSubjectId, s.getSubjectId())
                    .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                    .count();
            OfflineSyncStatusVO.OfflineSubjectMeta meta = new OfflineSyncStatusVO.OfflineSubjectMeta();
            meta.setSubjectId(s.getSubjectId());
            meta.setSubjectName(s.getSubjectName());
            meta.setCardCount(cnt == null ? 0L : cnt);
            vo.getSubjects().add(meta);
        }
        return vo;
    }

    private LocalDateTime parseUpdatedAfter(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return DateTimeParseUtil.parseFlexible(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private void flattenChapters(List<ChapterTreeVO> nodes, List<OfflineSyncPackVO.OfflineChapterItem> out) {
        if (nodes == null || nodes.isEmpty()) {
            return;
        }
        for (ChapterTreeVO node : nodes) {
            OfflineSyncPackVO.OfflineChapterItem item = new OfflineSyncPackVO.OfflineChapterItem();
            item.setChapterId(node.getChapterId());
            item.setSubjectId(node.getSubjectId());
            item.setParentId(node.getParentId());
            item.setChapterName(node.getChapterName());
            item.setOrderNum(node.getOrderNum());
            out.add(item);
            flattenChapters(node.getChildren(), out);
        }
    }

    private OfflineSyncPackVO.OfflineProgressItem toProgressItem(BizUserProgress p) {
        OfflineSyncPackVO.OfflineProgressItem item = new OfflineSyncPackVO.OfflineProgressItem();
        item.setCardId(p.getCardId());
        item.setStatus(p.getStatus());
        item.setEaseFactor(p.getEaseFactor());
        item.setRepetitions(p.getRepetitions());
        item.setIntervalDays(p.getIntervalDays());
        item.setFailStreak(p.getFailStreak());
        item.setNextReviewTime(p.getNextReviewTime());
        item.setUpdateTime(p.getUpdateTime());
        return item;
    }
}
