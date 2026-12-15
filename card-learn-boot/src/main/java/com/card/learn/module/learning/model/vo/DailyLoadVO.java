package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 每日复习负荷预览（一键顺延分散后）
 */
@Data
public class DailyLoadVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 日期 yyyy-MM-dd */
    private String date;

    /** 相对今天的天数偏移：0=今天，1..spreadDays=未来各天 */
    private Integer dayOffset;

    /** 当日待复习卡片数 */
    private Integer loadCount;

    public DailyLoadVO() {
    }

    public DailyLoadVO(String date, Integer dayOffset, Integer loadCount) {
        this.date = date;
        this.dayOffset = dayOffset;
        this.loadCount = loadCount;
    }
}
