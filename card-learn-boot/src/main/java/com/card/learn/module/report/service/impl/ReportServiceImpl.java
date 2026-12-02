package com.card.learn.module.report.service.impl;

import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.report.model.entity.BizLearningReport;
import com.card.learn.module.report.mapper.BizLearningReportMapper;
import com.card.learn.module.report.service.IReportService;
import com.card.learn.module.report.model.vo.ReportDetailVO;
import com.card.learn.module.report.model.vo.ReportListVO;
import com.card.learn.module.report.model.vo.ReportOverviewVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习报告Service实现
 * <p>
 * 负责报告的周期计算、持久化与读取；指标聚合下沉到 {@link ReportMetricsCalculator}。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements IReportService {

    /** 历史报告检索上限（用于周期命中判断） */
    private static final int LOOKUP_LIMIT = 100;

    private final BizLearningReportMapper reportMapper;

    private final ReportMetricsCalculator metricsCalculator;

    /** 注入 Spring 管理的 ObjectMapper（已注册 JavaTimeModule，可正确序列化 LocalDate/LocalDateTime） */
    private final ObjectMapper objectMapper;

    @Override
    public ReportDetailVO getCurrentReport(Long userId, String reportType) {
        LocalDate[] period = getCurrentPeriod(reportType);
        BizLearningReport existing = findExistingReport(userId, reportType, period[0], period[1]);
        if (existing != null) {
            return parseReport(existing);
        }
        return buildReport(userId, reportType, period[0], period[1]);
    }

    @Override
    public List<ReportListVO> getHistoryReports(Long userId, String reportType, Integer page, Integer size) {
        int offset = (page - 1) * size;
        List<ReportListVO> reports = reportMapper.selectReportList(userId, reportType, offset, size);
        if (reports == null || reports.isEmpty()) {
            return new ArrayList<>();
        }

        // 一次性批量取回报告实体，避免逐条 selectById 造成的 N+1 查询
        List<Long> reportIds = new ArrayList<>();
        for (ReportListVO report : reports) {
            if (report.getReportId() != null) {
                reportIds.add(report.getReportId());
            }
        }
        if (reportIds.isEmpty()) {
            return reports;
        }

        List<BizLearningReport> entities = reportMapper.selectBatchIds(reportIds);
        Map<Long, BizLearningReport> entityMap = new HashMap<>();
        if (entities != null) {
            for (BizLearningReport entity : entities) {
                if (entity != null && entity.getId() != null) {
                    entityMap.put(entity.getId(), entity);
                }
            }
        }

        for (ReportListVO report : reports) {
            BizLearningReport entity = entityMap.get(report.getReportId());
            if (entity == null || entity.getReportData() == null) {
                continue;
            }
            report.setOverview(extractOverview(entity));
        }
        return reports;
    }

    @Override
    public int getHistoryReportCount(Long userId, String reportType) {
        return reportMapper.selectReportCount(userId, reportType);
    }

    @Override
    public ReportDetailVO getReportById(Long reportId, Long userId) {
        BizLearningReport report = reportMapper.selectById(reportId);
        if (report == null || report.getUserId() == null || !report.getUserId().equals(userId)) {
            return null;
        }
        return parseReport(report);
    }

    @Override
    public void generateReport(Long userId, String reportType) {
        LocalDate[] period = getPreviousPeriod(reportType);

        BizLearningReport existing = findExistingReport(userId, reportType, period[0], period[1]);
        if (existing != null) {
            log.info("Report already exists for user={}, type={}, period={}~{}", userId, reportType, period[0], period[1]);
            return;
        }

        ReportDetailVO detail = buildReport(userId, reportType, period[0], period[1]);

        try {
            BizLearningReport entity = new BizLearningReport();
            entity.setUserId(userId);
            entity.setReportType(reportType);
            entity.setPeriodStart(period[0]);
            entity.setPeriodEnd(period[1]);
            entity.setReportData(objectMapper.writeValueAsString(detail));
            entity.setCreatedAt(LocalDateTime.now());
            reportMapper.insert(entity);
            log.info("Generated {} report for user={}, period={}~{}", reportType, userId, period[0], period[1]);
        } catch (Exception e) {
            log.error("Failed to save report for user={}", userId, e);
            throw new BusinessException(AppMessages.SYSTEM_ERROR);
        }
    }

    // ============ 内部方法 ============

    private ReportDetailVO buildReport(Long userId, String reportType, LocalDate startDate, LocalDate endDate) {
        ReportDetailVO detail = new ReportDetailVO();
        detail.setReportType(reportType);
        detail.setPeriodStart(startDate);
        detail.setPeriodEnd(endDate);
        detail.setOverview(metricsCalculator.buildOverview(userId, startDate, endDate));
        detail.setMasteryTrend(metricsCalculator.buildMasteryTrend(userId, startDate, endDate));
        detail.setSubjectAnalysis(metricsCalculator.buildSubjectAnalysis(userId, startDate, endDate));
        detail.setLearningHabits(metricsCalculator.buildLearningHabits(userId, startDate, endDate));
        detail.setWeakPoints(metricsCalculator.buildWeakPoints(userId));
        detail.setSuggestions(metricsCalculator.buildSuggestions(detail));
        return detail;
    }

    /**
     * 从报告 JSON 中抽取概览区块
     */
    private ReportOverviewVO extractOverview(BizLearningReport entity) {
        try {
            Map<String, Object> data = objectMapper.readValue(entity.getReportData(),
                    new TypeReference<Map<String, Object>>() {
                    });
            Object overviewObject = data.get("overview");
            if (!(overviewObject instanceof Map)) {
                return null;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> overview = (Map<String, Object>) overviewObject;
            ReportOverviewVO vo = new ReportOverviewVO();
            vo.setTotalCards(toInteger(overview.get("totalCards")));
            vo.setNewMastered(toInteger(overview.get("newMastered")));
            vo.setForgotten(toInteger(overview.get("forgotten")));
            vo.setStreakDays(toInteger(overview.get("streakDays")));
            vo.setStudyDuration(toInteger(overview.get("studyDuration")));
            return vo;
        } catch (Exception e) {
            log.warn("Failed to parse report data for id={}", entity.getId(), e);
            return null;
        }
    }

    private Integer toInteger(Object value) {
        if (value instanceof Number) {
            return Integer.valueOf(((Number) value).intValue());
        }
        return null;
    }

    /**
     * 获取当前周期日期范围
     */
    private LocalDate[] getCurrentPeriod(String reportType) {
        LocalDate today = LocalDate.now();
        if (AppConstants.REPORT_TYPE_MONTHLY.equals(reportType)) {
            return new LocalDate[]{
                    today.with(TemporalAdjusters.firstDayOfMonth()),
                    today.with(TemporalAdjusters.lastDayOfMonth())
            };
        }
        LocalDate start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new LocalDate[]{start, start.plusDays(6)};
    }

    /**
     * 获取上一个周期日期范围
     */
    private LocalDate[] getPreviousPeriod(String reportType) {
        LocalDate today = LocalDate.now();
        if (AppConstants.REPORT_TYPE_MONTHLY.equals(reportType)) {
            LocalDate lastMonth = today.minusMonths(1);
            return new LocalDate[]{
                    lastMonth.with(TemporalAdjusters.firstDayOfMonth()),
                    lastMonth.with(TemporalAdjusters.lastDayOfMonth())
            };
        }
        LocalDate lastWeek = today.minusWeeks(1);
        LocalDate start = lastWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new LocalDate[]{start, start.plusDays(6)};
    }

    /**
     * 查找已有报告
     */
    private BizLearningReport findExistingReport(Long userId, String reportType,
                                                 LocalDate startDate, LocalDate endDate) {
        List<ReportListVO> reports = reportMapper.selectReportList(userId, reportType, 0, LOOKUP_LIMIT);
        if (reports == null) {
            return null;
        }
        for (ReportListVO report : reports) {
            if (startDate.equals(report.getPeriodStart()) && endDate.equals(report.getPeriodEnd())) {
                return reportMapper.selectById(report.getReportId());
            }
        }
        return null;
    }

    /**
     * 解析已保存的报告
     */
    private ReportDetailVO parseReport(BizLearningReport entity) {
        try {
            ReportDetailVO detail = objectMapper.readValue(entity.getReportData(), ReportDetailVO.class);
            detail.setReportId(entity.getId());
            return detail;
        } catch (Exception e) {
            log.error("Failed to parse report data for id={}", entity.getId(), e);
            throw new BusinessException(AppMessages.SYSTEM_ERROR);
        }
    }
}
