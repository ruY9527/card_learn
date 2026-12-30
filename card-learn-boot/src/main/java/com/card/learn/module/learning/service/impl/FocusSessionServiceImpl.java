package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.community.support.StudyGroupPresenceSupport;
import com.card.learn.module.incentive.model.entity.BizExpLog;
import com.card.learn.module.incentive.service.ExpLevelService;
import com.card.learn.module.incentive.service.IBizExpLogService;
import com.card.learn.module.learning.mapper.BizFocusSessionMapper;
import com.card.learn.module.learning.model.dto.FocusFinishDTO;
import com.card.learn.module.learning.model.dto.FocusStartDTO;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.vo.FocusSummaryVO;
import com.card.learn.module.learning.service.IFocusSessionService;
import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 专注番茄钟会话服务实现（v2.9）
 * <p>安全与防刷：身份由服务端传入；经验奖励须实际时长 ≥ 10 分钟且每日最多 4 次有效番茄钟。</p>
 */
@Service
@RequiredArgsConstructor
public class FocusSessionServiceImpl implements IFocusSessionService {

    public static final int MIN_AWARD_MINUTES = 10;
    public static final int DAILY_AWARD_LIMIT = 4;
    public static final int FOCUS_AWARD_EXP = 20;
    private static final String EXP_SOURCE_TYPE = "FOCUS";
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_ABORTED = "ABORTED";

    private final BizFocusSessionMapper sessionMapper;
    private final IBizExpLogService expLogService;
    private final ExpLevelService expLevelService;
    private final StudyGroupPresenceSupport presenceSupport;

    private ILearnPlatformConfigService platformConfigService;

    @Autowired(required = false)
    public void setPlatformConfigService(ILearnPlatformConfigService platformConfigService) {
        this.platformConfigService = platformConfigService;
    }

    private int minAwardMinutes() {
        if (platformConfigService != null && platformConfigService.getConfig() != null
                && platformConfigService.getConfig().getFocus() != null) {
            return platformConfigService.getConfig().getFocus().getMinAwardMinutes();
        }
        return MIN_AWARD_MINUTES;
    }

    private int dailyAwardLimit() {
        if (platformConfigService != null && platformConfigService.getConfig() != null
                && platformConfigService.getConfig().getFocus() != null) {
            return platformConfigService.getConfig().getFocus().getDailyAwardLimit();
        }
        return DAILY_AWARD_LIMIT;
    }

    private int focusAwardExp() {
        if (platformConfigService != null && platformConfigService.getConfig() != null
                && platformConfigService.getConfig().getFocus() != null) {
            return platformConfigService.getConfig().getFocus().getAwardExp();
        }
        return FOCUS_AWARD_EXP;
    }

    @Override
    public BizFocusSession start(Long userId, FocusStartDTO dto) {
        requireUser(userId);
        FocusStartDTO req = dto == null ? new FocusStartDTO() : dto;
        BizFocusSession session = new BizFocusSession();
        session.setUserId(userId);
        session.setSubjectId(req.getSubjectId());
        session.setChapterId(req.getChapterId());
        session.setGroupId(req.getGroupId());
        String mode = req.getMode() == null || req.getMode().trim().isEmpty()
                ? "POMODORO" : req.getMode().trim().toUpperCase();
        session.setMode("CUSTOM".equals(mode) ? "CUSTOM" : "POMODORO");
        int planned = req.getPlannedMinutes() == null ? 25 : req.getPlannedMinutes();
        session.setPlannedMinutes(Math.max(1, Math.min(180, planned)));
        session.setActualMinutes(0);
        session.setCompletedCards(0);
        session.setStatus(STATUS_RUNNING);
        session.setStartedAt(LocalDateTime.now());
        sessionMapper.insert(session);
        presenceSupport.onFocusStart(userId, session);
        return session;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> finish(Long userId, Long sessionId, FocusFinishDTO dto) {
        requireUser(userId);
        if (sessionId == null) {
            throw new BusinessException("专注会话不存在");
        }
        BizFocusSession session = sessionMapper.selectById(sessionId);
        if (session == null || !userId.equals(session.getUserId())) {
            throw new BusinessException("专注会话不存在或无权访问");
        }
        if (!STATUS_RUNNING.equals(session.getStatus())) {
            throw new BusinessException("该专注会话已结束");
        }
        FocusFinishDTO req = dto == null ? new FocusFinishDTO() : dto;
        int actualMinutes = req.getActualMinutes() == null ? 0 : Math.max(0, Math.min(600, req.getActualMinutes()));
        int completedCards = req.getCompletedCards() == null ? 0 : Math.max(0, req.getCompletedCards());
        boolean aborted = Boolean.TRUE.equals(req.getAborted());
        session.setActualMinutes(actualMinutes);
        session.setCompletedCards(completedCards);
        session.setStatus(aborted ? STATUS_ABORTED : STATUS_COMPLETED);
        session.setFinishedAt(LocalDateTime.now());
        sessionMapper.updateById(session);
        presenceSupport.onFocusFinish(userId, session);

        int expAwarded = 0;
        int minAward = minAwardMinutes();
        int dailyLimit = dailyAwardLimit();
        int awardExp = focusAwardExp();
        int todayAwarded = countAwardedToday(userId);
        if (!aborted && actualMinutes >= minAward && todayAwarded < dailyLimit && awardExp > 0) {
            boolean ok = expLevelService.awardExpOnce(userId, awardExp, EXP_SOURCE_TYPE,
                    String.valueOf(sessionId), "完成专注番茄钟 " + actualMinutes + " 分钟");
            if (ok) {
                expAwarded = awardExp;
                todayAwarded++;
            }
        }
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("sessionId", sessionId);
        resp.put("status", session.getStatus());
        resp.put("actualMinutes", actualMinutes);
        resp.put("completedCards", completedCards);
        resp.put("expAwarded", expAwarded);
        resp.put("todayAwardedCount", todayAwarded);
        resp.put("dailyAwardLimit", dailyLimit);
        return resp;
    }

    private static final int TREND_DAYS = 7;
    private static final int RECENT_SESSION_LIMIT = 15;
    private static final int SUBJECT_STAT_LIMIT = 6;
    private static final DateTimeFormatter DATE_ISO_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_LABEL_FMT = DateTimeFormatter.ofPattern("MM-dd");

    @Override
    public FocusSummaryVO summary(Long userId) {
        requireUser(userId);
        List<BizFocusSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<BizFocusSession>().eq(BizFocusSession::getUserId, userId));
        if (sessions == null) {
            sessions = Collections.emptyList();
        }
        LocalDate today = LocalDate.now();
        FocusSummaryVO vo = new FocusSummaryVO();
        vo.setTotalSessions(sessions.size());
        vo.setDailyAwardLimit(dailyAwardLimit());

        Map<LocalDate, FocusSummaryVO.DailyPoint> trendMap = new LinkedHashMap<LocalDate, FocusSummaryVO.DailyPoint>();
        for (int i = TREND_DAYS - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            FocusSummaryVO.DailyPoint point = new FocusSummaryVO.DailyPoint();
            point.setDate(day.format(DATE_ISO_FMT));
            point.setLabel(day.format(DATE_LABEL_FMT));
            trendMap.put(day, point);
        }

        Map<Long, FocusSummaryVO.SubjectStat> subjectMap = new HashMap<Long, FocusSummaryVO.SubjectStat>();
        Set<LocalDate> activeDays = new HashSet<LocalDate>();

        int totalMinutes = 0;
        int completed = 0;
        int aborted = 0;
        int todayMinutes = 0;
        int totalCompletedCards = 0;
        int longestSessionMinutes = 0;

        for (BizFocusSession s : sessions) {
            int minutes = s.getActualMinutes() == null ? 0 : Math.max(0, s.getActualMinutes());
            int cards = s.getCompletedCards() == null ? 0 : Math.max(0, s.getCompletedCards());
            totalMinutes += minutes;
            totalCompletedCards += cards;
            if (minutes > longestSessionMinutes) {
                longestSessionMinutes = minutes;
            }
            if (STATUS_COMPLETED.equals(s.getStatus())) {
                completed++;
            } else if (STATUS_ABORTED.equals(s.getStatus())) {
                aborted++;
            }

            if (s.getStartedAt() != null) {
                LocalDate sessionDay = s.getStartedAt().toLocalDate();
                if (today.equals(sessionDay)) {
                    todayMinutes += minutes;
                }
                if (minutes > 0 || STATUS_COMPLETED.equals(s.getStatus())) {
                    activeDays.add(sessionDay);
                }
                FocusSummaryVO.DailyPoint point = trendMap.get(sessionDay);
                if (point != null) {
                    point.setMinutes(point.getMinutes() + minutes);
                    point.setSessions(point.getSessions() + 1);
                    point.setCompletedCards(point.getCompletedCards() + cards);
                }
            }

            Long subjKey = s.getSubjectId() == null ? 0L : s.getSubjectId();
            FocusSummaryVO.SubjectStat stat = subjectMap.get(subjKey);
            if (stat == null) {
                stat = new FocusSummaryVO.SubjectStat();
                stat.setSubjectId(s.getSubjectId());
                subjectMap.put(subjKey, stat);
            }
            stat.setMinutes(stat.getMinutes() + minutes);
            stat.setSessions(stat.getSessions() + 1);
            stat.setCompletedCards(stat.getCompletedCards() + cards);
        }

        vo.setCompletedSessions(completed);
        vo.setAbortedSessions(aborted);
        vo.setTotalMinutes(totalMinutes);
        vo.setTodayMinutes(todayMinutes);
        vo.setTotalCompletedCards(totalCompletedCards);
        vo.setLongestSessionMinutes(longestSessionMinutes);
        vo.setAvgMinutes(sessions.isEmpty() ? 0.0 : Math.round(totalMinutes * 10.0 / sessions.size()) / 10.0);
        vo.setCompletionRatePercent(sessions.isEmpty() ? 0 : (int) Math.round(completed * 100.0 / sessions.size()));
        vo.setCurrentStreakDays(calculateStreakDays(activeDays, today));
        vo.setTodayAwardedCount(countAwardedToday(userId));
        vo.setAwardedExpToday(vo.getTodayAwardedCount() * focusAwardExp());
        vo.setDailyTrend(new ArrayList<FocusSummaryVO.DailyPoint>(trendMap.values()));

        List<FocusSummaryVO.SubjectStat> subjectList = new ArrayList<FocusSummaryVO.SubjectStat>(subjectMap.values());
        Collections.sort(subjectList, new Comparator<FocusSummaryVO.SubjectStat>() {
            @Override
            public int compare(FocusSummaryVO.SubjectStat a, FocusSummaryVO.SubjectStat b) {
                int cmp = Integer.compare(b.getMinutes(), a.getMinutes());
                return cmp != 0 ? cmp : Integer.compare(b.getSessions(), a.getSessions());
            }
        });
        if (subjectList.size() > SUBJECT_STAT_LIMIT) {
            subjectList = new ArrayList<FocusSummaryVO.SubjectStat>(subjectList.subList(0, SUBJECT_STAT_LIMIT));
        }
        vo.setSubjectStats(subjectList);

        List<BizFocusSession> sorted = new ArrayList<BizFocusSession>(sessions);
        Collections.sort(sorted, new Comparator<BizFocusSession>() {
            @Override
            public int compare(BizFocusSession a, BizFocusSession b) {
                LocalDateTime ta = a.getStartedAt();
                LocalDateTime tb = b.getStartedAt();
                if (ta != null && tb != null) {
                    int cmp = tb.compareTo(ta);
                    if (cmp != 0) {
                        return cmp;
                    }
                } else if (ta == null && tb != null) {
                    return 1;
                } else if (ta != null) {
                    return -1;
                }
                long ia = a.getSessionId() == null ? 0L : a.getSessionId();
                long ib = b.getSessionId() == null ? 0L : b.getSessionId();
                return Long.compare(ib, ia);
            }
        });
        List<FocusSummaryVO.SessionItem> recent = new ArrayList<FocusSummaryVO.SessionItem>();
        int limit = Math.min(RECENT_SESSION_LIMIT, sorted.size());
        for (int i = 0; i < limit; i++) {
            BizFocusSession s = sorted.get(i);
            FocusSummaryVO.SessionItem item = new FocusSummaryVO.SessionItem();
            item.setSessionId(s.getSessionId());
            item.setSubjectId(s.getSubjectId());
            item.setGroupId(s.getGroupId());
            item.setMode(s.getMode());
            item.setPlannedMinutes(s.getPlannedMinutes());
            item.setActualMinutes(s.getActualMinutes());
            item.setCompletedCards(s.getCompletedCards());
            item.setStatus(s.getStatus());
            item.setStartedAt(s.getStartedAt());
            item.setFinishedAt(s.getFinishedAt());
            recent.add(item);
        }
        vo.setRecentSessions(recent);
        return vo;
    }

    private int calculateStreakDays(Set<LocalDate> activeDays, LocalDate today) {
        if (activeDays.isEmpty()) {
            return 0;
        }
        LocalDate cursor = activeDays.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (activeDays.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private int countAwardedToday(Long userId) {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        Long count = expLogService.count(new LambdaQueryWrapper<BizExpLog>()
                .eq(BizExpLog::getUserId, userId)
                .eq(BizExpLog::getSourceType, EXP_SOURCE_TYPE)
                .ge(BizExpLog::getCreateTime, start));
        return count == null ? 0 : count.intValue();
    }

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
    }
}
