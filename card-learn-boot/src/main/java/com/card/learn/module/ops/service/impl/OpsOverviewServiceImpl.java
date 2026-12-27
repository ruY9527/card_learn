package com.card.learn.module.ops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.infrastructure.web.RateLimitSupport;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.service.IBizAiUsageLogService;
import com.card.learn.module.community.service.IBizFeedbackService;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.content.service.IBizKnowledgeEdgeService;
import com.card.learn.module.incentive.model.entity.BizUserDailyCount;
import com.card.learn.module.incentive.service.IBizUserDailyCountService;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.service.IBizFocusSessionService;
import com.card.learn.module.learning.service.IBizUserLearningProfileService;
import com.card.learn.module.ops.model.vo.OpsOverviewVO;
import com.card.learn.module.ops.model.vo.RateLimitStatusVO;
import com.card.learn.module.ops.model.vo.SlowApiVO;
import com.card.learn.module.ops.service.IOpsOverviewService;
import com.card.learn.module.system.model.entity.SysRequestLog;
import com.card.learn.module.system.service.ISysRequestLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v3.0 运营可观测总览服务实现（聚合既有表数据，只读，无新增中间件）
 */
@Service
@RequiredArgsConstructor
public class OpsOverviewServiceImpl implements IOpsOverviewService {

    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String AUDIT_PENDING = "0";
    private static final String EDGE_PENDING = "PENDING";
    private static final String ALGORITHM_FSRS = "FSRS";
    private static final int AI_WINDOW_DAYS = 7;
    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final SecurityUtils securityUtils;
    private final IBizUserDailyCountService dailyCountService;
    private final IBizFocusSessionService focusSessionService;
    private final IBizUserLearningProfileService learningProfileService;
    private final IBizAiUsageLogService aiUsageLogService;
    private final IBizCardDraftService cardDraftService;
    private final IBizKnowledgeEdgeService knowledgeEdgeService;
    private final IBizFeedbackService feedbackService;
    private final ISysRequestLogService sysRequestLogService;
    private final RateLimitSupport rateLimitSupport;

    @Override
    public OpsOverviewVO getOverview() {
        requireAdmin();
        OpsOverviewVO vo = new OpsOverviewVO();
        vo.setActive(buildActive());
        vo.setAlgorithm(buildAlgorithm());
        vo.setAi(buildAi());
        vo.setBacklog(buildBacklog());
        vo.setGeneratedAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return vo;
    }

    @Override
    public List<SlowApiVO> getSlowApis(int limit) {
        requireAdmin();
        int topN = Math.max(1, Math.min(50, limit));
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        List<SysRequestLog> logs = sysRequestLogService.list(
                new LambdaQueryWrapper<SysRequestLog>()
                        .ge(SysRequestLog::getCreateTime, since)
                        .select(SysRequestLog::getRequestMethod, SysRequestLog::getRequestUrl,
                                SysRequestLog::getExecutionTime, SysRequestLog::getStatus));
        Map<String, SlowApiVO> aggregated = new LinkedHashMap<String, SlowApiVO>();
        Map<String, SlowApiAccumulator> accumulators = new LinkedHashMap<String, SlowApiAccumulator>();
        if (logs != null) {
            for (SysRequestLog log : logs) {
                String url = log.getRequestUrl() == null || log.getRequestUrl().trim().isEmpty()
                        ? "UNKNOWN" : log.getRequestUrl().trim();
                String method = log.getRequestMethod() == null ? "UNKNOWN" : log.getRequestMethod().trim().toUpperCase();
                String key = method + " " + url;
                SlowApiVO item = aggregated.get(key);
                if (item == null) {
                    item = new SlowApiVO();
                    item.setRequestMethod(method);
                    item.setRequestUrl(url);
                    aggregated.put(key, item);
                }
                long cost = log.getExecutionTime() == null ? 0L : Math.max(0L, log.getExecutionTime());
                item.setRequestCount(item.getRequestCount() + 1);
                item.setMaxExecutionTimeMs(Math.max(item.getMaxExecutionTimeMs(), cost));
                if ("0".equals(log.getStatus())) {
                    item.setErrorCount(item.getErrorCount() + 1);
                }
                SlowApiAccumulator acc = accumulators.get(key);
                if (acc == null) {
                    acc = new SlowApiAccumulator();
                    accumulators.put(key, acc);
                }
                acc.totalCost += cost;
            }
        }
        List<SlowApiVO> result = new ArrayList<SlowApiVO>();
        for (Map.Entry<String, SlowApiVO> entry : aggregated.entrySet()) {
            SlowApiVO item = entry.getValue();
            SlowApiAccumulator acc = accumulators.get(entry.getKey());
            item.setAvgExecutionTimeMs(
                    item.getRequestCount() == 0 ? 0L : Math.round(acc.totalCost * 1.0 / item.getRequestCount()));
            item.setErrorRatePercent(round2(item.getErrorCount() * 100.0 / item.getRequestCount()));
            result.add(item);
        }
        Collections.sort(result, new Comparator<SlowApiVO>() {
            @Override
            public int compare(SlowApiVO a, SlowApiVO b) {
                int cmp = Long.compare(b.getAvgExecutionTimeMs(), a.getAvgExecutionTimeMs());
                return cmp != 0 ? cmp : Long.compare(b.getMaxExecutionTimeMs(), a.getMaxExecutionTimeMs());
            }
        });
        return result.size() <= topN ? result : new ArrayList<SlowApiVO>(result.subList(0, topN));
    }

    @Override
    public RateLimitStatusVO getRateLimitStatus() {
        requireAdmin();
        RateLimitSupport.StatusVO source = rateLimitSupport.getStatus();
        RateLimitStatusVO vo = new RateLimitStatusVO();
        vo.setLimitPerMinute(source.getLimitPerMinute());
        vo.setWindowSeconds(source.getWindowSeconds());
        vo.setBlockedLast1Hour(source.getBlockedLast1Hour());
        vo.setFailOpenTotal(source.getFailOpenTotal());
        vo.setProtectedPaths(new ArrayList<String>(source.getProtectedPaths()));
        return vo;
    }

    private void requireAdmin() {
        if (!securityUtils.isAdmin()) {
            throw new BusinessException("仅管理员可访问运营总览");
        }
    }

    private static class SlowApiAccumulator {
        private long totalCost;
    }

    private OpsOverviewVO.ActiveBlock buildActive() {
        LocalDate today = LocalDate.now();
        OpsOverviewVO.ActiveBlock active = new OpsOverviewVO.ActiveBlock();
        List<BizUserDailyCount> counts = dailyCountService.list(
                new LambdaQueryWrapper<BizUserDailyCount>().eq(BizUserDailyCount::getCountDate, today));
        if (counts != null) {
            java.util.Set<Long> activeUsers = new java.util.HashSet<Long>();
            int swipes = 0;
            for (BizUserDailyCount c : counts) {
                int learn = c.getLearnCount() == null ? 0 : c.getLearnCount();
                int master = c.getMasterCount() == null ? 0 : c.getMasterCount();
                int review = c.getReviewCount() == null ? 0 : c.getReviewCount();
                if (learn + master + review > 0 && c.getUserId() != null) {
                    activeUsers.add(c.getUserId());
                }
                swipes += learn;
            }
            active.setDau(activeUsers.size());
            active.setTodaySwipeCount(swipes);
        }
        LocalDateTime dayStart = today.atStartOfDay();
        Long focusCount = focusSessionService.count(new LambdaQueryWrapper<BizFocusSession>()
                .eq(BizFocusSession::getStatus, STATUS_COMPLETED)
                .ge(BizFocusSession::getStartedAt, dayStart));
        active.setTodayFocusCount(focusCount == null ? 0 : focusCount.intValue());
        return active;
    }

    private OpsOverviewVO.AlgorithmBlock buildAlgorithm() {
        OpsOverviewVO.AlgorithmBlock block = new OpsOverviewVO.AlgorithmBlock();
        List<BizUserLearningProfile> profiles = learningProfileService.list();
        int sm2 = 0;
        int fsrs = 0;
        int calibrated = 0;
        if (profiles != null) {
            for (BizUserLearningProfile p : profiles) {
                if (ALGORITHM_FSRS.equalsIgnoreCase(p.getSchedulerAlgorithm())) {
                    fsrs++;
                } else {
                    sm2++;
                }
                if (p.getFsrsCalibratedAt() != null) {
                    calibrated++;
                }
            }
        }
        int total = sm2 + fsrs;
        block.setSm2Users(sm2);
        block.setFsrsUsers(fsrs);
        block.setCalibratedUsers(calibrated);
        block.setSm2Percent(total == 0 ? 0.0 : round2(sm2 * 100.0 / total));
        block.setFsrsPercent(total == 0 ? 0.0 : round2(fsrs * 100.0 / total));
        return block;
    }

    private OpsOverviewVO.AiBlock buildAi() {
        OpsOverviewVO.AiBlock block = new OpsOverviewVO.AiBlock();
        LocalDateTime start = LocalDate.now().minusDays(AI_WINDOW_DAYS - 1L).atStartOfDay();
        List<BizAiUsageLog> logs = aiUsageLogService.list(
                new LambdaQueryWrapper<BizAiUsageLog>().ge(BizAiUsageLog::getCreateTime, start));
        Map<String, OpsOverviewVO.DailyAiUsage> byDay = new LinkedHashMap<String, OpsOverviewVO.DailyAiUsage>();
        int calls = 0;
        int failed = 0;
        long tokens = 0;
        if (logs != null) {
            for (BizAiUsageLog log : logs) {
                String date = log.getCreateTime() == null ? "" : log.getCreateTime().format(DAY_FORMATTER);
                OpsOverviewVO.DailyAiUsage daily = byDay.get(date);
                if (daily == null) {
                    daily = new OpsOverviewVO.DailyAiUsage();
                    daily.setDate(date);
                    byDay.put(date, daily);
                }
                daily.setCallCount(daily.getCallCount() + 1);
                boolean isFailure = (log.getSuccess() != null && log.getSuccess() == 0)
                        || (log.getErrorMsg() != null && !log.getErrorMsg().trim().isEmpty());
                if (isFailure) {
                    failed++;
                    daily.setFailedCount(daily.getFailedCount() + 1);
                }
                int used = log.getTotalTokens() == null ? 0 : log.getTotalTokens();
                tokens += used;
                daily.setTotalTokens(daily.getTotalTokens() + used);
                calls++;
            }
        }
        block.setLast7DaysCalls(calls);
        block.setLast7DaysFailedOrDegraded(failed);
        block.setLast7DaysTokens(tokens);
        block.setFailureDegradeRatePercent(calls == 0 ? 0.0 : round2(failed * 100.0 / calls));
        block.setDailyUsage(new ArrayList<OpsOverviewVO.DailyAiUsage>(byDay.values()));
        return block;
    }

    private OpsOverviewVO.BacklogBlock buildBacklog() {
        OpsOverviewVO.BacklogBlock block = new OpsOverviewVO.BacklogBlock();
        Long drafts = cardDraftService.count(
                new LambdaQueryWrapper<com.card.learn.module.content.model.entity.BizCardDraft>()
                        .eq(com.card.learn.module.content.model.entity.BizCardDraft::getAuditStatus, AUDIT_PENDING));
        Long edges = knowledgeEdgeService.count(
                new LambdaQueryWrapper<com.card.learn.module.content.model.entity.BizKnowledgeEdge>()
                        .eq(com.card.learn.module.content.model.entity.BizKnowledgeEdge::getAuditStatus, EDGE_PENDING));
        Long feedback = feedbackService.count(
                new LambdaQueryWrapper<com.card.learn.module.community.model.entity.BizFeedback>()
                        .eq(com.card.learn.module.community.model.entity.BizFeedback::getStatus, AUDIT_PENDING));
        int d = drafts == null ? 0 : drafts.intValue();
        int e = edges == null ? 0 : edges.intValue();
        int f = feedback == null ? 0 : feedback.intValue();
        block.setPendingCardDrafts(d);
        block.setPendingGraphEdges(e);
        block.setPendingFeedback(f);
        block.setTotalPending(d + e + f);
        return block;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
