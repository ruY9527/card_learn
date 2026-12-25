package com.card.learn.module.learning.support;

import com.card.learn.module.learning.model.vo.FavoriteCardVO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

/**
 * 收藏夹 Markdown 复盘清单纯构建器（v4.1）
 * <p>
 * 输出题干、参考答案、个人备注与收藏时间，供考前复盘讲义下载与小程序复制。
 */
public final class FavoriteMarkdownBuilder {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FavoriteMarkdownBuilder() {
    }

    public static String build(List<FavoriteCardVO> cards, LocalDate exportDate) {
        List<FavoriteCardVO> list = cards == null ? Collections.<FavoriteCardVO>emptyList() : cards;
        LocalDate date = exportDate == null ? LocalDate.now() : exportDate;
        StringBuilder sb = new StringBuilder();
        sb.append("# 收藏夹复盘清单\n\n");
        sb.append("> 导出日期：").append(date.format(DATE_FMT))
                .append(" · 共 ").append(list.size()).append(" 张 · 按收藏时间倒序\n\n");
        if (list.isEmpty()) {
            sb.append("当前收藏夹为空，暂无需要复盘的卡片。\n");
            return sb.toString();
        }
        int index = 1;
        for (FavoriteCardVO card : list) {
            if (card == null) {
                continue;
            }
            String subject = blankTo(card.getSubjectName(), "未知科目");
            String front = flatten(card.getFrontContent());
            String back = flatten(card.getBackContent());
            sb.append("## ").append(index).append(". [").append(subject).append("] ")
                    .append(front).append("\n\n");
            sb.append("- 参考答案：").append(back).append("\n");
            if (card.getRemark() != null && card.getRemark().trim().length() > 0) {
                sb.append("- 个人备注：").append(flatten(card.getRemark())).append("\n");
            }
            if (card.getFavoriteTime() != null) {
                sb.append("- 收藏时间：").append(card.getFavoriteTime().format(DATE_TIME_FMT)).append("\n");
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
