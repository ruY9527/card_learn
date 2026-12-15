package com.card.learn.module.learning.reminder;

import com.card.learn.module.learning.model.vo.SmartReviewCardVO;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 复习提醒发送上下文
 */
@Data
public class ReminderContext {

    /** 接收用户ID */
    private Long userId;

    /** 提醒日期 */
    private LocalDate remindDate;

    /** 今日待复习卡片数 */
    private Integer dueCount;

    /** TOP 高优卡片（最多 3 张） */
    private List<SmartReviewCardVO> topCards;

    /** 通道跳过/失败原因（由通道回填） */
    private String errorMsg;

    public ReminderContext() {
    }

    public ReminderContext(Long userId, LocalDate remindDate, Integer dueCount, List<SmartReviewCardVO> topCards) {
        this.userId = userId;
        this.remindDate = remindDate;
        this.dueCount = dueCount;
        this.topCards = topCards;
    }

    /**
     * 标记未发送原因
     */
    public void markFailure(String message) {
        this.errorMsg = message;
    }
}
