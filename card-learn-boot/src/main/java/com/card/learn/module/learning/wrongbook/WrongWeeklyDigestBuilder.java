package com.card.learn.module.learning.wrongbook;

import com.card.learn.module.learning.model.vo.SubjectWrongCountVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.model.vo.WrongWeeklyDigestVO;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 个人近 7 天错题复盘周报纯计算组件（v3.2）
 * <p>
 * 聚合近 7 天错题分布、重复失败 Top-5 卡片、按科目占比与下周建议每日攻克张数。
 * 无 Spring 依赖，便于单元测试；空数据时输出安全兜底结果。
 */
public final class WrongWeeklyDigestBuilder {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int REPEAT_THRESHOLD = 2;

    private WrongWeeklyDigestBuilder() {
    }

    public static WrongWeeklyDigestVO build(List<WrongCardVO> wrongCards,
                                            List<SubjectWrongCountVO> subjectCounts,
                                            LocalDate today) {
        LocalDate anchor = today == null ? LocalDate.now() : today;
        LocalDate start = anchor.minusDays(6);
        WrongWeeklyDigestVO vo = new WrongWeeklyDigestVO();
        vo.setRangeStart(start.format(DATE_FMT));
        vo.setRangeEnd(anchor.format(DATE_FMT));

        List<WrongCardVO> cards = wrongCards == null ? Collections.<WrongCardVO>emptyList() : wrongCards;
        int total = cards.size();
        vo.setTotalWrongCount(total);

        int recentCount = 0;
        int repeatCount = 0;
        List<WrongCardVO> repeatCards = new ArrayList<WrongCardVO>();
        for (WrongCardVO c : cards) {
            if (c == null) {
                continue;
            }
            if (isWithinWindow(c.getLastStudyTime(), start, anchor)) {
                recentCount++;
            }
            int streak = c.getFailStreak() == null ? 0 : c.getFailStreak();
            if (streak >= REPEAT_THRESHOLD) {
                repeatCount++;
                repeatCards.add(c);
            }
        }
        vo.setRecentWrongCount(recentCount);
        vo.setRepeatFailCount(repeatCount);

        Collections.sort(repeatCards, new Comparator<WrongCardVO>() {
            @Override
            public int compare(WrongCardVO a, WrongCardVO b) {
                int sa = a.getFailStreak() == null ? 0 : a.getFailStreak();
                int sb = b.getFailStreak() == null ? 0 : b.getFailStreak();
                if (sa != sb) {
                    return Integer.compare(sb, sa);
                }
                LocalDateTime ta = a.getLastStudyTime();
                LocalDateTime tb = b.getLastStudyTime();
                if (ta == null && tb == null) {
                    return Long.compare(a.getCardId() == null ? 0L : a.getCardId(),
                            b.getCardId() == null ? 0L : b.getCardId());
                }
                if (ta == null) {
                    return 1;
                }
                if (tb == null) {
                    return -1;
                }
                return tb.compareTo(ta);
            }
        });

        int topSize = Math.min(5, repeatCards.size());
        for (int i = 0; i < topSize; i++) {
            WrongCardVO c = repeatCards.get(i);
            WrongWeeklyDigestVO.TopRepeatCardVO item = new WrongWeeklyDigestVO.TopRepeatCardVO();
            item.setCardId(c.getCardId());
            item.setSubjectId(c.getSubjectId());
            item.setSubjectName(c.getSubjectName());
            item.setFrontContent(c.getFrontContent());
            item.setFailStreak(c.getFailStreak() == null ? 0 : c.getFailStreak());
            item.setLastStudyTime(c.getLastStudyTime() == null ? "" : c.getLastStudyTime().format(TIME_FMT));
            vo.getTopRepeatCards().add(item);
        }

        List<SubjectWrongCountVO> counts = subjectCounts == null
                ? Collections.<SubjectWrongCountVO>emptyList() : subjectCounts;
        int subjectTotal = 0;
        for (SubjectWrongCountVO s : counts) {
            subjectTotal += s.getCount();
        }
        for (SubjectWrongCountVO s : counts) {
            WrongWeeklyDigestVO.SubjectShareVO share = new WrongWeeklyDigestVO.SubjectShareVO();
            share.setSubjectId(s.getSubjectId());
            share.setSubjectName(s.getSubjectName());
            share.setCount(s.getCount());
            share.setPercent(subjectTotal == 0 ? 0.0
                    : Math.round((s.getCount() * 1000.0) / subjectTotal) / 10.0);
            vo.getSubjectShares().add(share);
        }

        int suggested = 0;
        if (repeatCount > 0) {
            suggested = (repeatCount + 6) / 7;
        } else if (recentCount > 0) {
            suggested = (recentCount + 6) / 7;
        }
        vo.setSuggestedDailyCards(suggested == 0 ? 0 : Math.min(100, Math.max(1, suggested)));
        vo.setAdvice(buildAdvice(total, recentCount, repeatCount, vo.getSuggestedDailyCards()));
        return vo;
    }

    private static boolean isWithinWindow(LocalDateTime time, LocalDate start, LocalDate end) {
        if (time == null) {
            return false;
        }
        LocalDate d = time.toLocalDate();
        return !d.isBefore(start) && !d.isAfter(end);
    }

    private static String buildAdvice(int total, int recent, int repeat, int suggested) {
        if (total == 0) {
            return "近 7 天暂无错题，保持当前节奏，继续按计划刷卡巩固即可。";
        }
        if (repeat == 0) {
            return "近 7 天有 " + recent + " 张错题，暂无连续失败的高危卡片，建议每日攻克 " + suggested + " 张并按时复习。";
        }
        return "近 7 天有 " + recent + " 张错题，其中 " + repeat
                + " 张连续失败 ≥2 次，建议下周优先攻克 Top-5 高危卡片，每日目标 " + suggested + " 张。";
    }
}
