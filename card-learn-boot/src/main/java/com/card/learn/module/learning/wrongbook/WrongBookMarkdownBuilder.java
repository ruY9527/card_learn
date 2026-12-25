package com.card.learn.module.learning.wrongbook;

import com.card.learn.module.learning.model.vo.WrongCardVO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

/**
 * 错题本 Markdown 复盘清单纯构建器（v3.8）
 * <p>
 * 输出题干、参考答案与连续不熟次数，供考前复盘讲义下载与小程序复制。
 */
public final class WrongBookMarkdownBuilder {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private WrongBookMarkdownBuilder() {
    }

    public static String build(List<WrongCardVO> cards, LocalDate exportDate) {
        List<WrongCardVO> list = cards == null ? Collections.<WrongCardVO>emptyList() : cards;
        LocalDate date = exportDate == null ? LocalDate.now() : exportDate;
        StringBuilder sb = new StringBuilder();
        sb.append("# 错题本复盘清单\n\n");
        sb.append("> 导出日期：").append(date.format(DATE_FMT))
                .append(" · 共 ").append(list.size()).append(" 张 · 按连续不熟次数降序\n\n");
        if (list.isEmpty()) {
            sb.append("当前错题本为空，暂无需要复盘的卡片。\n");
            return sb.toString();
        }
        int index = 1;
        for (WrongCardVO card : list) {
            if (card == null) {
                continue;
            }
            String subject = blankTo(card.getSubjectName(), "未知科目");
            String front = flatten(card.getFrontContent());
            String back = flatten(card.getBackContent());
            int streak = card.getFailStreak() == null ? 0 : card.getFailStreak();
            sb.append("## ").append(index).append(". [").append(subject).append("] ")
                    .append(front).append("\n\n");
            sb.append("- 连续不熟次数：").append(streak).append("\n");
            sb.append("- 参考答案：").append(back).append("\n");
            if (card.getLastStudyTime() != null) {
                sb.append("- 上次学习：").append(card.getLastStudyTime().format(
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
            }
            sb.append("\n");
            index++;
        }
        return sb.toString();
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.trim().length() == 0 ? fallback : value.trim();
    }

    private static String flatten(String content) {
        if (content == null) {
            return "（无内容）";
        }
        return content.replace("\r\n", " ").replace("\n", " ").replace("\r", " ").trim();
    }
}
