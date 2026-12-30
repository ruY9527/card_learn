package com.card.learn.module.system.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 学习端全模块统一平台配置（v6.8，持久化于 sys_config.learn_platform_config）
 */
@Data
public class LearnPlatformConfigDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<ShortcutItem> shortcuts = new ArrayList<ShortcutItem>();
    private FocusRule focus = new FocusRule();
    private QuizRule quiz = new QuizRule();
    private SprintRiskRule sprintRisk = new SprintRiskRule();
    private AudioRule audio = new AudioRule();
    private RoadmapRule roadmap = new RoadmapRule();
    private CommunityRule community = new CommunityRule();

    @Data
    public static class ShortcutItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String key;
        private String path;
        private String icon;
        private String title;
        private String desc;
        private boolean enabled = true;
        private boolean primary = false;
        private int sortOrder = 0;
    }

    @Data
    public static class FocusPresetItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private int minutes;
        private String label;
    }

    @Data
    public static class FocusRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private int minAwardMinutes = 10;
        private int dailyAwardLimit = 4;
        private int awardExp = 20;
        private int dailyGoalMinutes = 60;
        private List<FocusPresetItem> presets = new ArrayList<FocusPresetItem>();
    }

    @Data
    public static class QuizRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private int defaultCount = 10;
        private int defaultTimeLimitMinutes = 15;
        private boolean defaultSyncToSm2 = true;
    }

    @Data
    public static class SprintRiskRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private int defaultTopK = 20;
        private int cheatSheetTopK = 30;
        private int highRiskThreshold = 70;
        private int mediumRiskThreshold = 40;
    }

    @Data
    public static class AudioRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private int defaultLimit = 20;
        private double defaultRate = 1.0;
        private int defaultPauseSeconds = 4;
        /** DIFFICULTY_DESC / LATEST_DESC / RANDOM */
        private String sortStrategy = "DIFFICULTY_DESC";
    }

    @Data
    public static class RoadmapTemplateItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String title;
        private String targetExamDate;
        private int dailyNewCards = 20;
        private int sprintReserveDays = 14;
        private String description;
    }

    @Data
    public static class RoadmapRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private int defaultDailyNewCards = 20;
        private int defaultSprintReserveDays = 14;
        private List<RoadmapTemplateItem> templates = new ArrayList<RoadmapTemplateItem>();
    }

    @Data
    public static class CommunityRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean allowPublicDeck = true;
        private boolean allowCreateGroup = true;
        private int maxCardsPerDeck = 500;
        private int defaultGroupMaxMembers = 50;
    }
}
