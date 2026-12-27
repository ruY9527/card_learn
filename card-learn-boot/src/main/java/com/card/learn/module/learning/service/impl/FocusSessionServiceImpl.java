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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
        int todayAwarded = countAwardedToday(userId);
        if (!aborted && actualMinutes >= MIN_AWARD_MINUTES && todayAwarded < DAILY_AWARD_LIMIT) {
            boolean ok = expLevelService.awardExpOnce(userId, FOCUS_AWARD_EXP, EXP_SOURCE_TYPE,
                    String.valueOf(sessionId), "完成专注番茄钟 " + actualMinutes + " 分钟");
            if (ok) {
                expAwarded = FOCUS_AWARD_EXP;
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
        return resp;
    }

    @Override
    public FocusSummaryVO summary(Long userId) {
        requireUser(userId);
        List<BizFocusSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<BizFocusSession>().eq(BizFocusSession::getUserId, userId));
        LocalDate today = LocalDate.now();
        FocusSummaryVO vo = new FocusSummaryVO();
        vo.setTotalSessions(sessions.size());
        vo.setDailyAwardLimit(DAILY_AWARD_LIMIT);
        int totalMinutes = 0;
        int completed = 0;
        int todayMinutes = 0;
        for (BizFocusSession s : sessions) {
            int minutes = s.getActualMinutes() == null ? 0 : s.getActualMinutes();
            totalMinutes += minutes;
            if (STATUS_COMPLETED.equals(s.getStatus())) {
                completed++;
            }
            if (s.getStartedAt() != null && today.equals(s.getStartedAt().toLocalDate())) {
                todayMinutes += minutes;
            }
        }
        vo.setCompletedSessions(completed);
        vo.setTotalMinutes(totalMinutes);
        vo.setTodayMinutes(todayMinutes);
        vo.setAvgMinutes(sessions.isEmpty() ? 0.0 : Math.round(totalMinutes * 10.0 / sessions.size()) / 10.0);
        vo.setTodayAwardedCount(countAwardedToday(userId));
        vo.setAwardedExpToday(vo.getTodayAwardedCount() * FOCUS_AWARD_EXP);
        return vo;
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
