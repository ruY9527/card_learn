package com.card.learn.module.community.group;

import com.card.learn.module.community.model.entity.BizStudyGroupCheckin;
import com.card.learn.module.community.model.vo.GroupRankingVO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 研友小组本周打卡排行榜纯计算组件（v2.1）
 */
public final class GroupCheckinRanker {

    private GroupCheckinRanker() {
    }

    public static GroupRankingVO rank(
            Long groupId,
            int totalMembers,
            LocalDate today,
            List<BizStudyGroupCheckin> recentCheckins) {
        GroupRankingVO vo = new GroupRankingVO();
        vo.setGroupId(groupId);
        vo.setTotalMembers(Math.max(0, totalMembers));

        Map<Long, Set<LocalDate>> daysByUser = new HashMap<Long, Set<LocalDate>>();
        Map<Long, Integer> cardsByUser = new HashMap<Long, Integer>();
        Set<Long> todayUsers = new HashSet<Long>();

        if (recentCheckins != null) {
            for (BizStudyGroupCheckin c : recentCheckins) {
                if (c.getUserId() == null || c.getCheckinDate() == null) {
                    continue;
                }
                daysByUser.computeIfAbsent(c.getUserId(), k -> new HashSet<LocalDate>()).add(c.getCheckinDate());
                int prevCards = cardsByUser.containsKey(c.getUserId()) ? cardsByUser.get(c.getUserId()) : 0;
                cardsByUser.put(c.getUserId(), prevCards + (c.getStudiedCards() == null ? 0 : c.getStudiedCards()));
                if (today != null && today.equals(c.getCheckinDate())) {
                    todayUsers.add(c.getUserId());
                }
            }
        }

        vo.setTodayCheckinCount(todayUsers.size());
        vo.setTodayCheckinRatePercent(totalMembers <= 0
                ? 0.0 : Math.round((todayUsers.size() * 1000.0) / totalMembers) / 10.0);

        List<GroupRankingVO.RankItem> items = new ArrayList<GroupRankingVO.RankItem>();
        for (Map.Entry<Long, Set<LocalDate>> entry : daysByUser.entrySet()) {
            GroupRankingVO.RankItem item = new GroupRankingVO.RankItem();
            item.setUserId(entry.getKey());
            item.setCheckinDays(entry.getValue().size());
            item.setTotalCards(cardsByUser.get(entry.getKey()));
            item.setCheckedInToday(todayUsers.contains(entry.getKey()));
            items.add(item);
        }
        items.sort(new Comparator<GroupRankingVO.RankItem>() {
            @Override
            public int compare(GroupRankingVO.RankItem a, GroupRankingVO.RankItem b) {
                int cmp = Integer.compare(b.getCheckinDays(), a.getCheckinDays());
                if (cmp != 0) {
                    return cmp;
                }
                cmp = Integer.compare(b.getTotalCards(), a.getTotalCards());
                return cmp != 0 ? cmp : Long.compare(a.getUserId(), b.getUserId());
            }
        });
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setRank(i + 1);
        }
        vo.setRankings(items);
        return vo;
    }
}
