package com.card.learn.module.learning.backup;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.question.model.vo.QuestionBackupItemVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 个人记忆资产归档的序列化、校验与版本兼容组件（v2.8，纯编解码无数据库依赖）。
 * <p>归档结构固定为 schemaVersion="1.0"，仅包含学习进度(FSRS/SM-2)、收藏、卡组与算法偏好，
 * 不含密码/Token 等敏感信息，并对单次恢复数量上限做严格校验防超大 JSON 内存溢出。</p>
 */
@Component
public class MemoryArchiveSupport {

    public static final String SCHEMA_VERSION = "1.0";
    public static final int MAX_ARCHIVE_CHARS = 8 * 1024 * 1024;
    public static final int MAX_PROGRESSES = 20000;
    public static final int MAX_FAVORITES = 20000;
    public static final int MAX_DECKS = 1000;

    private final ObjectMapper objectMapper;

    public MemoryArchiveSupport(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String serialize(MemoryArchivePayload payload) {
        if (payload == null) {
            throw new BusinessException("归档内容为空");
        }
        payload.setSchemaVersion(SCHEMA_VERSION);
        validate(payload);
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (IOException e) {
            throw new BusinessException("记忆资产序列化失败");
        }
    }

    public MemoryArchivePayload deserialize(String archiveJson) {
        if (archiveJson == null || archiveJson.trim().isEmpty()) {
            throw new BusinessException("归档内容为空");
        }
        if (archiveJson.length() > MAX_ARCHIVE_CHARS) {
            throw new BusinessException("归档文件过大，超过 8MB 上限");
        }
        MemoryArchivePayload payload;
        try {
            payload = objectMapper.readValue(archiveJson, MemoryArchivePayload.class);
        } catch (IOException e) {
            throw new BusinessException("归档 JSON 格式非法");
        }
        if (payload == null) {
            throw new BusinessException("归档内容为空");
        }
        if (!SCHEMA_VERSION.equals(payload.getSchemaVersion())) {
            throw new BusinessException("不支持的归档版本: " + payload.getSchemaVersion());
        }
        validate(payload);
        return payload;
    }

    public void validate(MemoryArchivePayload payload) {
        if (payload.getProgresses() == null) {
            payload.setProgresses(new ArrayList<ProgressItem>());
        }
        if (payload.getFavoriteCardIds() == null) {
            payload.setFavoriteCardIds(new ArrayList<Long>());
        }
        if (payload.getDecks() == null) {
            payload.setDecks(new ArrayList<DeckItem>());
        }
        if (payload.getQuestionStats() == null) {
            payload.setQuestionStats(new ArrayList<QuestionBackupItemVO>());
        }
        if (payload.getProgresses().size() > MAX_PROGRESSES) {
            throw new BusinessException("归档学习进度条数超过上限 " + MAX_PROGRESSES);
        }
        if (payload.getFavoriteCardIds().size() > MAX_FAVORITES) {
            throw new BusinessException("归档收藏数量超过上限 " + MAX_FAVORITES);
        }
        if (payload.getDecks().size() > MAX_DECKS) {
            throw new BusinessException("归档卡组数量超过上限 " + MAX_DECKS);
        }
        for (ProgressItem item : payload.getProgresses()) {
            if (item == null || item.getCardId() == null) {
                throw new BusinessException("归档学习进度包含无效卡片ID");
            }
        }
        for (Long cardId : payload.getFavoriteCardIds()) {
            if (cardId == null) {
                throw new BusinessException("归档收藏包含无效卡片ID");
            }
        }
        for (DeckItem deck : payload.getDecks()) {
            if (deck == null || deck.getDeckName() == null || deck.getDeckName().trim().isEmpty()) {
                throw new BusinessException("归档卡组名称不能为空");
            }
        }
    }

    @Data
    public static class MemoryArchivePayload {
        private String schemaVersion = SCHEMA_VERSION;
        private String exportedAt;
        private LearningProfileItem learningProfile;
        private List<ProgressItem> progresses = new ArrayList<ProgressItem>();
        private List<Long> favoriteCardIds = new ArrayList<Long>();
        private List<DeckItem> decks = new ArrayList<DeckItem>();
        private List<QuestionBackupItemVO> questionStats = new ArrayList<QuestionBackupItemVO>();
    }

    @Data
    public static class LearningProfileItem {
        private String schedulerAlgorithm;
        private Double desiredRetention;
        private Integer dailyReviewCap;
        private Integer reminderEnabled;
        private Integer reminderHour;
        private Integer quietHourStart;
        private Integer quietHourEnd;
        private Integer emailReminderEnabled;
        private Integer pushReminderEnabled;
        private String fsrsCustomWeightsJson;
    }

    @Data
    public static class ProgressItem {
        private Long cardId;
        private Integer status;
        private Double easeFactor;
        private Integer repetitions;
        private Integer intervalDays;
        private String nextReviewTime;
        private Integer failStreak;
        private Integer lastQuality;
        private Double fsrsStability;
        private Double fsrsDifficulty;
        private String fsrsState;
        private String lastReviewTime;
    }

    @Data
    public static class DeckItem {
        private String deckName;
        private String description;
        private String coverTheme;
        private Integer isPublic;
        private Long subjectId;
        private List<Long> cardIds = new ArrayList<Long>();
    }
}
