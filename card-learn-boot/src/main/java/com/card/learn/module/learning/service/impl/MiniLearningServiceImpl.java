package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.StudyStatus;
import com.card.learn.common.util.IdParseUtil;
import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.model.dto.CardStudyHistoryQueryDTO;
import com.card.learn.module.learning.model.dto.MiniProgressDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.dto.StudiedCardQueryDTO;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.CardStudyHistoryVO;
import com.card.learn.module.learning.model.vo.StudiedCardVO;
import com.card.learn.module.learning.model.vo.StudyHistoryRecordVO;
import com.card.learn.module.learning.model.vo.SubjectStatsVO;
import com.card.learn.module.learning.model.vo.UserStatsVO;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.learning.service.MiniLearningService;
import com.card.learn.module.learning.support.MiniLearningStatsSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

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
    private final IBizUserProgressService progressService;
    private final IBizStudyHistoryService studyHistoryService;
    private final ILearningService learningService;
    private final MiniLearningStatsSupport statsSupport;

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
        stats.setTotal((long) cardIds.size());
        stats.setLearned(statsSupport.countProgress(parsedUserId, cardIds, null, STATUS_MIXED));
        stats.setMastered(statsSupport.countProgress(parsedUserId, cardIds, STATUS_MASTERED, null));
        stats.setReview(statsSupport.countProgress(parsedUserId, cardIds, STATUS_MIXED, null));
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
        progress.setUserId(null);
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
        studyHistoryService.recordHistory(null, dto.getCardId(), dto.getStatus(), dto.getSource());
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
            return new ArrayList<MiniCardDTO>();
        }
        List<Long> cardIds = progressList.stream().map(BizUserProgress::getCardId).collect(Collectors.toList());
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
        List<Long> keywordCardIds = resolveKeywordCardIds(queryDTO.getKeyword());
        if (keywordCardIds != null && keywordCardIds.isEmpty()) {
            Page<StudiedCardVO> empty = new Page<StudiedCardVO>(queryDTO.getPageNum(), queryDTO.getPageSize());
            empty.setRecords(Collections.<StudiedCardVO>emptyList());
            empty.setTotal(0);
            return empty;
        }

        Page<BizStudyHistory> page = studyHistoryService.lambdaQuery()
                .eq(parsedUserId != null, BizStudyHistory::getUserId, parsedUserId)
                .in(keywordCardIds != null, BizStudyHistory::getCardId, keywordCardIds)
                .select(BizStudyHistory::getUserId, BizStudyHistory::getCardId)
                .groupBy(BizStudyHistory::getUserId, BizStudyHistory::getCardId)
                .orderByDesc(BizStudyHistory::getCardId)
                .page(new Page<BizStudyHistory>(queryDTO.getPageNum(), queryDTO.getPageSize()));

        List<BizStudyHistory> records = page.getRecords();
        Page<StudiedCardVO> result = new Page<StudiedCardVO>(queryDTO.getPageNum(), queryDTO.getPageSize());
        result.setTotal(page.getTotal());
        if (records.isEmpty()) {
            result.setRecords(new ArrayList<StudiedCardVO>());
            return result;
        }

        List<Long> cardIds = records.stream().map(BizStudyHistory::getCardId).distinct().collect(Collectors.toList());
        Set<Long> userIds = records.stream().map(BizStudyHistory::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<BizCard> cards = cardService.listByIds(cardIds);
        Map<Long, BizCard> cardMap = cards.stream().collect(Collectors.toMap(BizCard::getCardId, c -> c));
        Set<Long> subjectIds = cards.stream().map(BizCard::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, String> subjectNameMap = statsSupport.buildSubjectNameMap(subjectIds);
        Map<Long, String> nicknameMap = statsSupport.buildNicknameMap(userIds);
        Map<String, Integer> countMap = statsSupport.buildStudyCountMap(cardIds);
        Map<String, BizStudyHistory> lastRecordMap = statsSupport.buildLastRecordMap(cardIds);

        List<StudiedCardVO> voList = new ArrayList<StudiedCardVO>();
        for (BizStudyHistory record : records) {
            BizCard card = cardMap.get(record.getCardId());
            if (card == null) {
                continue;
            }
            String key = statsSupport.historyKey(record.getUserId(), record.getCardId());
            BizStudyHistory lastRecord = record.getUserId() == null ? null : lastRecordMap.get(key);
            Integer count = record.getUserId() == null ? null : countMap.get(key);

            StudiedCardVO vo = new StudiedCardVO();
            vo.setUserId(record.getUserId());
            vo.setNickname(nicknameMap.get(record.getUserId()));
            vo.setCardId(record.getCardId());
            vo.setSubjectId(card.getSubjectId());
            vo.setSubjectName(subjectNameMap.get(card.getSubjectId()));
            vo.setFrontContent(card.getFrontContent());
            vo.setDifficultyLevel(card.getDifficultyLevel());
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
                .page(new Page<BizStudyHistory>(queryDTO.getPageNum(), queryDTO.getPageSize()));

        BizCard card = cardService.getById(cardId);
        Set<Long> userIds = page.getRecords().stream()
                .map(BizStudyHistory::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> nicknameMap = statsSupport.buildNicknameMap(userIds);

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

    private List<Long> resolveKeywordCardIds(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return null;
        }
        return cardService.lambdaQuery()
                .like(BizCard::getFrontContent, keyword.trim())
                .select(BizCard::getCardId)
                .list().stream()
                .map(BizCard::getCardId)
                .collect(Collectors.toList());
    }
}
