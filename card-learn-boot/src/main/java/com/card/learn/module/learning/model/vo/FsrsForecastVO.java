package com.card.learn.module.learning.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * FSRS 未来负荷与记忆保留率预测（What-If Simulator）VO（v1.9）
 */
@Data
public class FsrsForecastVO {

    private Integer forecastDays;

    private Double simulatedRetention;

    private Integer totalTrackedCards;

    private Double avgDailyDue;

    private List<DailyForecastItem> dailyItems = new ArrayList<DailyForecastItem>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyForecastItem {
        private String date;
        private Integer estimatedDueCount;
        private Double expectedAvgRetentionPercent;
    }
}
