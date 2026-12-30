package com.card.learn.module.learning.converter;

import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.vo.ChapterTreeVO;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.DeckItem;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.LearningProfileItem;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.ProgressItem;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.OfflineSyncPackVO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 个人记忆备份与离线增量同步对象转换器（MapStruct 编译期生成）
 */
@Mapper(componentModel = "spring")
public interface BackupSyncConverter {

    BackupSyncConverter INSTANCE = Mappers.getMapper(BackupSyncConverter.class);

    DateTimeFormatter ISO_TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    LearningProfileItem toProfileItem(BizUserLearningProfile entity);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", ignore = true)
    void mergeProfileFromBackup(LearningProfileItem source, @MappingTarget BizUserLearningProfile target);

    @Mapping(target = "nextReviewTime", source = "nextReviewTime", qualifiedByName = "formatIsoTs")
    @Mapping(target = "lastReviewTime", source = "lastReviewTime", qualifiedByName = "formatIsoTs")
    ProgressItem toProgressItem(BizUserProgress entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "nextReviewTime", source = "nextReviewTime", qualifiedByName = "parseIsoTs")
    @Mapping(target = "lastReviewTime", source = "lastReviewTime", qualifiedByName = "parseIsoTs")
    void copyProgressFromBackup(ProgressItem source, @MappingTarget BizUserProgress target);

    @Mapping(target = "cardIds", source = "cardIds")
    DeckItem toDeckItem(BizUserDeck entity, List<Long> cardIds);

    @Mapping(target = "deckId", ignore = true)
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "delFlag", constant = "0")
    void copyDeckFromBackup(DeckItem source, @MappingTarget BizUserDeck target);

    @Mapping(target = "cardType", source = "cardType", defaultValue = "QA")
    @Mapping(target = "difficultyLevel", source = "difficultyLevel", defaultValue = "3")
    OfflineSyncPackVO.OfflineCardItem toOfflineCardItem(BizCard card);

    OfflineSyncPackVO.OfflineProgressItem toOfflineProgressItem(BizUserProgress progress);

    OfflineSyncPackVO.OfflineChapterItem toOfflineChapterItem(ChapterTreeVO node);

    @Named("formatIsoTs")
    default String formatIsoTs(LocalDateTime dt) {
        return dt == null ? null : dt.format(ISO_TS);
    }

    @Named("parseIsoTs")
    default LocalDateTime parseIsoTs(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), ISO_TS);
        } catch (Exception e) {
            return null;
        }
    }
}
