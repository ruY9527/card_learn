package com.card.learn.module.report.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizMajorService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.report.service.ILearningStatsService;
import com.card.learn.module.learning.model.vo.DailyLearnTrendVO;
import com.card.learn.module.report.model.vo.DashboardStatsVO;
import com.card.learn.module.report.model.vo.DayLearnDetailVO;
import com.card.learn.module.learning.model.vo.LearningStatsVO;
import com.card.learn.module.learning.model.vo.SubjectLearnStatsVO;
import com.card.learn.module.learning.model.vo.UserLearnRankVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import com.card.learn.common.constant.StudyStatus;

/**
 * 学习数据统计Service实现
 */
@Service
@RequiredArgsConstructor
public class LearningStatsServiceImpl implements ILearningStatsService {

    private final IBizUserProgressService progressService;
    private final IBizStudyHistoryService studyHistoryService;
    private final IBizMajorService majorService;
    private final IBizSubjectService subjectService;
    private final IBizCardService cardService;
    private final IBizTagService tagService;

    @Override
    public DashboardStatsVO getDashboardStats() {
        DashboardStatsVO stats = new DashboardStatsVO();
        stats.setMajorCount(majorService.count());
        stats.setSubjectCount(subjectService.count());
        stats.setCardCount(cardService.count());
        stats.setTagCount(tagService.count());
        return stats;
    }

    @Override
    public LearningStatsVO getOverallStats(Long userId) {
        LearningStatsVO stats = progressService.getOverallStats(userId);
        if (stats == null) {
            stats = new LearningStatsVO();
            stats.setTotalCards(0L);
            stats.setLearnDays(0L);
            stats.setTotalLearnRecords(0L);
            stats.setUnlearnedCount(0L);
            stats.setFuzzyCount(0L);
            stats.setMasteredCount(0L);
            stats.setLearnedRate(java.math.BigDecimal.ZERO);
        }
        return stats;
    }

    @Override
    public List<DailyLearnTrendVO> getDailyTrend(Integer days, Long userId) {
        if (days == null || days <= 0) {
            days = 30;
        }
        String startDate = LocalDate.now().minusDays(days).format(DateTimeFormatter.ISO_LOCAL_DATE);
        return studyHistoryService.getDailyTrend(startDate, userId);
    }

    @Override
    public List<UserLearnRankVO> getUserRanking(Integer limit) {
        if (limit == null || limit <= 0) {
            limit = 10;
        }
        return progressService.getUserRanking(limit);
    }

    @Override
    public List<SubjectLearnStatsVO> getSubjectStats(Long userId) {
        return progressService.getSubjectStats(userId);
    }

    @Override
    public DayLearnDetailVO getDayDetail(Long userId, String date) {
        LocalDate ld = LocalDate.parse(date);
        LocalDateTime startTime = ld.atStartOfDay();
        LocalDateTime endTime = ld.atTime(LocalTime.MAX);

        List<BizStudyHistory> records = studyHistoryService.listByUserAndDateRange(userId, startTime, endTime);

        DayLearnDetailVO vo = new DayLearnDetailVO();
        vo.setDate(date);
        vo.setTotalCount(records.size());
        vo.setMasteredCount(0);
        vo.setFuzzyCount(0);
        vo.setAgainCount(0);
        vo.setCards(new ArrayList<>());

        if (records.isEmpty()) {
            return vo;
        }

        // 批量查询卡片信息
        Set<Long> cardIds = records.stream().map(BizStudyHistory::getCardId).collect(Collectors.toSet());
        Map<Long, BizCard> cardMap = new HashMap<>();
        if (!cardIds.isEmpty()) {
            for (BizCard card : cardService.listByIds(cardIds)) {
                cardMap.put(card.getCardId(), card);
            }
        }

        // 批量查询科目信息
        Set<Long> subjectIds = cardMap.values().stream()
                .map(BizCard::getSubjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> subjectNameMap = new HashMap<>();
        if (!subjectIds.isEmpty()) {
            for (BizSubject subject : subjectService.listByIds(subjectIds)) {
                subjectNameMap.put(subject.getSubjectId(), subject.getSubjectName());
            }
        }

        // 组装卡片列表
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");
        for (BizStudyHistory record : records) {
            DayLearnDetailVO.DayCardItem item = new DayLearnDetailVO.DayCardItem();
            item.setCardId(record.getCardId());
            item.setStatus(record.getStatus());
            item.setSource(record.getSource());
            if (record.getCreateTime() != null) {
                item.setStudyTime(record.getCreateTime().format(timeFmt));
            }

            BizCard card = cardMap.get(record.getCardId());
            if (card != null) {
                item.setFrontContent(card.getFrontContent());
                item.setSubjectName(subjectNameMap.getOrDefault(card.getSubjectId(), AppMessages.UNKNOWN_SUBJECT));
            } else {
                item.setFrontContent(AppMessages.CARD_DELETED);
                item.setSubjectName(AppMessages.UNKNOWN_SUBJECT);
            }

            vo.getCards().add(item);

            // 统计各状态数量
            if (record.getStatus() != null) {
                if (StudyStatus.isMastered(record.getStatus())) {
                    vo.setMasteredCount(vo.getMasteredCount() + 1);
                } else if (StudyStatus.isVague(record.getStatus())) {
                    vo.setFuzzyCount(vo.getFuzzyCount() + 1);
                } else {
                    vo.setAgainCount(vo.getAgainCount() + 1);
                }
            }
        }

        return vo;
    }
}
