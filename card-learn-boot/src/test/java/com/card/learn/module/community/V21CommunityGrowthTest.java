package com.card.learn.module.community;

import com.card.learn.common.constant.PushProviderType;
import com.card.learn.module.community.group.GroupCheckinRanker;
import com.card.learn.module.community.model.entity.BizStudyGroupCheckin;
import com.card.learn.module.community.model.vo.GroupRankingVO;
import com.card.learn.module.learning.plaza.DeckPlazaScorer;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class V21CommunityGrowthTest {

    @Test
    void deckPlazaScorerComputesHotScoreAndRatingAverage() {
        double score = DeckPlazaScorer.computeHotScore(10, 5, new BigDecimal("4.50"), 4);
        assertEquals(62.0, score, 1e-6);

        // 新增一条 5 星评价：(4.0*2 + 5) / 3 = 4.33
        BigDecimal nextAvg = DeckPlazaScorer.recomputeAverage(new BigDecimal("4.00"), 2, null, 5);
        assertEquals(new BigDecimal("4.33"), nextAvg);

        // 同一用户改评 4 -> 2：(4.0*2 - 4 + 2) / 2 = 3.00
        BigDecimal updatedAvg = DeckPlazaScorer.recomputeAverage(new BigDecimal("4.00"), 2, 4, 2);
        assertEquals(new BigDecimal("3.00"), updatedAvg);

        assertEquals(1, DeckPlazaScorer.clampRating(0));
        assertEquals(5, DeckPlazaScorer.clampRating(9));
    }

    @Test
    void groupCheckinRankerRanksByDaysThenCards() {
        LocalDate today = LocalDate.of(2026, 12, 19);
        BizStudyGroupCheckin c1 = checkin(10L, today, 30);
        BizStudyGroupCheckin c2 = checkin(10L, today.minusDays(1), 20);
        BizStudyGroupCheckin c3 = checkin(20L, today.minusDays(2), 100);

        GroupRankingVO vo = GroupCheckinRanker.rank(1L, 4, today, Arrays.asList(c1, c2, c3));
        assertEquals(4, vo.getTotalMembers());
        assertEquals(1, vo.getTodayCheckinCount());
        assertEquals(25.0, vo.getTodayCheckinRatePercent(), 1e-6);
        assertEquals(2, vo.getRankings().size());

        assertEquals(1, vo.getRankings().get(0).getRank());
        assertEquals(10L, vo.getRankings().get(0).getUserId());
        assertEquals(2, vo.getRankings().get(0).getCheckinDays());
        assertEquals(50, vo.getRankings().get(0).getTotalCards());
        assertTrue(vo.getRankings().get(0).isCheckedInToday());

        assertEquals(2, vo.getRankings().get(1).getRank());
        assertEquals(20L, vo.getRankings().get(1).getUserId());
        assertFalse(vo.getRankings().get(1).isCheckedInToday());
    }

    @Test
    void pushProviderTypeResolvesSafely() {
        assertEquals(PushProviderType.WECHAT_MINI, PushProviderType.fromCode("wechat_mini"));
        assertEquals(PushProviderType.WEBHOOK, PushProviderType.fromCode("WEBHOOK"));
        assertEquals(PushProviderType.NONE, PushProviderType.fromCode("unknown"));
        assertEquals(PushProviderType.NONE, PushProviderType.fromCode(null));
    }

    private static BizStudyGroupCheckin checkin(Long userId, LocalDate date, int cards) {
        BizStudyGroupCheckin c = new BizStudyGroupCheckin();
        c.setGroupId(1L);
        c.setUserId(userId);
        c.setCheckinDate(date);
        c.setStudiedCards(cards);
        return c;
    }
}
