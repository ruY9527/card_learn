package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.backup.MemoryArchiveSupport;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.DeckItem;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.LearningProfileItem;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.MemoryArchivePayload;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.ProgressItem;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.entity.BizUserFavorite;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IMemoryBackupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人记忆资产备份与幂等恢复实现（v2.8）
 * <p>所有读写严格以服务端 SecurityUtils 解析出的 userId 为边界，严禁覆盖其他用户数据。</p>
 */
@Service
@RequiredArgsConstructor
public class MemoryBackupServiceImpl implements IMemoryBackupService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final BizUserProgressMapper progressMapper;
    private final BizUserFavoriteMapper favoriteMapper;
    private final BizUserDeckMapper deckMapper;
    private final BizUserDeckCardMapper deckCardMapper;
    private final BizUserLearningProfileMapper profileMapper;
    private final MemoryArchiveSupport archiveSupport;

    @Override
    public String exportArchive(Long userId) {
        requireUser(userId);
        MemoryArchivePayload payload = new MemoryArchivePayload();
        payload.setSchemaVersion(MemoryArchiveSupport.SCHEMA_VERSION);
        payload.setExportedAt(LocalDateTime.now().format(TS));

        BizUserLearningProfile profile = profileMapper.selectOne(
                new LambdaQueryWrapper<BizUserLearningProfile>().eq(BizUserLearningProfile::getUserId, userId));
        payload.setLearningProfile(toProfileItem(profile));

        List<BizUserProgress> progresses = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));
        List<ProgressItem> progressItems = new ArrayList<ProgressItem>();
        for (BizUserProgress p : progresses) {
            progressItems.add(toProgressItem(p));
        }
        payload.setProgresses(progressItems);

        List<BizUserFavorite> favorites = favoriteMapper.selectList(
                new LambdaQueryWrapper<BizUserFavorite>().eq(BizUserFavorite::getUserId, userId));
        List<Long> favoriteIds = new ArrayList<Long>();
        for (BizUserFavorite f : favorites) {
            favoriteIds.add(f.getCardId());
        }
        payload.setFavoriteCardIds(favoriteIds);

        List<BizUserDeck> decks = deckMapper.selectList(
                new LambdaQueryWrapper<BizUserDeck>().eq(BizUserDeck::getUserId, userId)
                        .ne(BizUserDeck::getDelFlag, "1"));
        List<DeckItem> deckItems = new ArrayList<DeckItem>();
        for (BizUserDeck d : decks) {
            deckItems.add(toDeckItem(d));
        }
        payload.setDecks(deckItems);
        return archiveSupport.serialize(payload);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> restoreArchive(Long userId, String archive, boolean dryRun) {
        requireUser(userId);
        MemoryArchivePayload payload = archiveSupport.deserialize(archive);
        Map<String, Object> stats = new HashMap<String, Object>();
        stats.put("dryRun", dryRun);
        stats.put("schemaVersion", payload.getSchemaVersion());
        stats.put("progressCount", payload.getProgresses().size());
        stats.put("favoriteCount", payload.getFavoriteCardIds().size());
        stats.put("deckCount", payload.getDecks().size());
        stats.put("progressCreated", 0);
        stats.put("progressUpdated", 0);
        stats.put("favoriteCreated", 0);
        stats.put("deckCreated", 0);
        stats.put("deckUpdated", 0);
        if (dryRun) {
            return stats;
        }

        int progressCreated = 0;
        int progressUpdated = 0;
        for (ProgressItem item : payload.getProgresses()) {
            BizUserProgress existing = progressMapper.selectByUserIdAndCardId(userId, item.getCardId());
            BizUserProgress target = existing == null ? new BizUserProgress() : existing;
            target.setUserId(userId);
            target.setCardId(item.getCardId());
            target.setStatus(item.getStatus());
            target.setEaseFactor(item.getEaseFactor());
            target.setRepetitions(item.getRepetitions());
            target.setIntervalDays(item.getIntervalDays());
            target.setNextReviewTime(parseTs(item.getNextReviewTime()));
            target.setFailStreak(item.getFailStreak());
            target.setLastQuality(item.getLastQuality());
            target.setFsrsStability(item.getFsrsStability());
            target.setFsrsDifficulty(item.getFsrsDifficulty());
            target.setFsrsState(item.getFsrsState());
            target.setLastReviewTime(parseTs(item.getLastReviewTime()));
            if (existing == null) {
                progressMapper.insert(target);
                progressCreated++;
            } else {
                progressMapper.updateById(target);
                progressUpdated++;
            }
        }

        int favoriteCreated = 0;
        for (Long cardId : payload.getFavoriteCardIds()) {
            Long exists = favoriteMapper.selectCount(
                    new LambdaQueryWrapper<BizUserFavorite>()
                            .eq(BizUserFavorite::getUserId, userId)
                            .eq(BizUserFavorite::getCardId, cardId));
            if (exists == null || exists == 0L) {
                BizUserFavorite favorite = new BizUserFavorite();
                favorite.setUserId(userId);
                favorite.setCardId(cardId);
                favoriteMapper.insert(favorite);
                favoriteCreated++;
            }
        }

        int deckCreated = 0;
        int deckUpdated = 0;
        for (DeckItem item : payload.getDecks()) {
            BizUserDeck existing = deckMapper.selectOne(
                    new LambdaQueryWrapper<BizUserDeck>()
                            .eq(BizUserDeck::getUserId, userId)
                            .eq(BizUserDeck::getDeckName, item.getDeckName()));
            BizUserDeck deck = existing == null ? new BizUserDeck() : existing;
            deck.setUserId(userId);
            deck.setDeckName(item.getDeckName());
            deck.setDescription(item.getDescription());
            deck.setCoverTheme(item.getCoverTheme());
            deck.setIsPublic(item.getIsPublic());
            deck.setSubjectId(item.getSubjectId());
            deck.setDelFlag("0");
            if (existing == null) {
                deckMapper.insert(deck);
                deckCreated++;
            } else {
                deckMapper.updateById(deck);
                deckUpdated++;
            }
            syncDeckCards(deck.getDeckId(), item.getCardIds());
        }

        if (payload.getLearningProfile() != null) {
            restoreProfile(userId, payload.getLearningProfile());
        }
        stats.put("progressCreated", progressCreated);
        stats.put("progressUpdated", progressUpdated);
        stats.put("favoriteCreated", favoriteCreated);
        stats.put("deckCreated", deckCreated);
        stats.put("deckUpdated", deckUpdated);
        return stats;
    }

    private void syncDeckCards(Long deckId, List<Long> cardIds) {
        deckCardMapper.delete(new LambdaQueryWrapper<BizUserDeckCard>()
                .eq(BizUserDeckCard::getDeckId, deckId));
        if (cardIds == null) {
            return;
        }
        int order = 0;
        for (Long cardId : cardIds) {
            if (cardId == null) {
                continue;
            }
            BizUserDeckCard link = new BizUserDeckCard();
            link.setDeckId(deckId);
            link.setCardId(cardId);
            link.setSortOrder(order++);
            deckCardMapper.insert(link);
        }
    }

    private void restoreProfile(Long userId, LearningProfileItem item) {
        BizUserLearningProfile profile = profileMapper.selectOne(
                new LambdaQueryWrapper<BizUserLearningProfile>().eq(BizUserLearningProfile::getUserId, userId));
        if (profile == null) {
            profile = new BizUserLearningProfile();
            profile.setUserId(userId);
        }
        if (item.getSchedulerAlgorithm() != null) profile.setSchedulerAlgorithm(item.getSchedulerAlgorithm());
        if (item.getDesiredRetention() != null) profile.setDesiredRetention(item.getDesiredRetention());
        if (item.getDailyReviewCap() != null) profile.setDailyReviewCap(item.getDailyReviewCap());
        if (item.getReminderEnabled() != null) profile.setReminderEnabled(item.getReminderEnabled());
        if (item.getReminderHour() != null) profile.setReminderHour(item.getReminderHour());
        if (item.getQuietHourStart() != null) profile.setQuietHourStart(item.getQuietHourStart());
        if (item.getQuietHourEnd() != null) profile.setQuietHourEnd(item.getQuietHourEnd());
        if (item.getEmailReminderEnabled() != null) profile.setEmailReminderEnabled(item.getEmailReminderEnabled());
        if (item.getPushReminderEnabled() != null) profile.setPushReminderEnabled(item.getPushReminderEnabled());
        if (item.getFsrsCustomWeightsJson() != null) profile.setFsrsCustomWeightsJson(item.getFsrsCustomWeightsJson());
        if (profile.getId() == null) {
            profileMapper.insert(profile);
        } else {
            profileMapper.updateById(profile);
        }
    }

    private LearningProfileItem toProfileItem(BizUserLearningProfile p) {
        LearningProfileItem item = new LearningProfileItem();
        if (p == null) {
            return item;
        }
        item.setSchedulerAlgorithm(p.getSchedulerAlgorithm());
        item.setDesiredRetention(p.getDesiredRetention());
        item.setDailyReviewCap(p.getDailyReviewCap());
        item.setReminderEnabled(p.getReminderEnabled());
        item.setReminderHour(p.getReminderHour());
        item.setQuietHourStart(p.getQuietHourStart());
        item.setQuietHourEnd(p.getQuietHourEnd());
        item.setEmailReminderEnabled(p.getEmailReminderEnabled());
        item.setPushReminderEnabled(p.getPushReminderEnabled());
        item.setFsrsCustomWeightsJson(p.getFsrsCustomWeightsJson());
        return item;
    }

    private ProgressItem toProgressItem(BizUserProgress p) {
        ProgressItem item = new ProgressItem();
        item.setCardId(p.getCardId());
        item.setStatus(p.getStatus());
        item.setEaseFactor(p.getEaseFactor());
        item.setRepetitions(p.getRepetitions());
        item.setIntervalDays(p.getIntervalDays());
        item.setNextReviewTime(p.getNextReviewTime() == null ? null : p.getNextReviewTime().format(TS));
        item.setFailStreak(p.getFailStreak());
        item.setLastQuality(p.getLastQuality());
        item.setFsrsStability(p.getFsrsStability());
        item.setFsrsDifficulty(p.getFsrsDifficulty());
        item.setFsrsState(p.getFsrsState());
        item.setLastReviewTime(p.getLastReviewTime() == null ? null : p.getLastReviewTime().format(TS));
        return item;
    }

    private DeckItem toDeckItem(BizUserDeck d) {
        DeckItem item = new DeckItem();
        item.setDeckName(d.getDeckName());
        item.setDescription(d.getDescription());
        item.setCoverTheme(d.getCoverTheme());
        item.setIsPublic(d.getIsPublic());
        item.setSubjectId(d.getSubjectId());
        List<BizUserDeckCard> links = deckCardMapper.selectList(
                new LambdaQueryWrapper<BizUserDeckCard>().eq(BizUserDeckCard::getDeckId, d.getDeckId())
                        .orderByAsc(BizUserDeckCard::getSortOrder));
        List<Long> cardIds = new ArrayList<Long>();
        for (BizUserDeckCard link : links) {
            cardIds.add(link.getCardId());
        }
        item.setCardIds(cardIds);
        return item;
    }

    private LocalDateTime parseTs(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), TS);
        } catch (Exception e) {
            return null;
        }
    }

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
    }
}
