package com.card.learn.module.community.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
public class GroupRankingVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long groupId;
    private int totalMembers;
    private int todayCheckinCount;
    private double todayCheckinRatePercent;
    private List<RankItem> rankings = new ArrayList<RankItem>();

    @Data
    public static class RankItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private int rank;
        private Long userId;
        private int checkinDays;
        private int totalCards;
        private boolean checkedInToday;
    }
}
