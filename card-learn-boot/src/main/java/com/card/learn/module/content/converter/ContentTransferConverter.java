package com.card.learn.module.content.converter;

import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizTransferLog;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.ObsidianSyncVO;
import com.card.learn.module.content.transfer.ObsidianMarkdownCodec;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.ArrayList;
import java.util.List;

/**
 * 内容导入导出与 Obsidian 同步对象转换器（MapStruct 编译期生成）
 */
@Mapper(componentModel = "spring", imports = {ArrayList.class})
public interface ContentTransferConverter {

    ContentTransferConverter INSTANCE = Mappers.getMapper(ContentTransferConverter.class);

    @Mapping(target = "cardType", source = "card.cardType", defaultValue = "QA")
    @Mapping(target = "chapter", source = "chapter")
    @Mapping(target = "tags", source = "tags")
    ObsidianMarkdownCodec.SourceCard toObsidianSourceCard(BizCard card, String chapter, List<String> tags);

    @Mapping(target = "tags", expression = "java(doc.getTags() == null ? new ArrayList<String>() : doc.getTags())")
    @Mapping(target = "action", source = "action")
    @Mapping(target = "reason", source = "reason")
    ObsidianSyncVO.Item toObsidianSyncItem(ObsidianMarkdownCodec.ObsidianDocument doc, String action, String reason);

    @Mapping(target = "index", source = "index")
    @Mapping(target = "cardType", source = "card.cardType", defaultValue = "QA")
    @Mapping(target = "difficultyLevel", source = "card.difficultyLevel", defaultValue = "3")
    @Mapping(target = "chapterPath", source = "chapterPath")
    @Mapping(target = "tags", source = "tags")
    @Mapping(target = "resources", ignore = true)
    ImportCardItem toImportCardItem(BizCard card, int index, String chapterPath, List<String> tags);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", source = "userId", defaultValue = "0L")
    @Mapping(target = "totalCount", source = "summary.total")
    @Mapping(target = "insertedCount", source = "summary.inserted")
    @Mapping(target = "updatedCount", source = "summary.updated")
    @Mapping(target = "skippedCount", source = "summary.skipped")
    @Mapping(target = "failedCount", source = "summary.failed")
    @Mapping(target = "createTime", ignore = true)
    BizTransferLog toTransferLog(Long userId, String direction, String format, String scopeType,
                                 Long scopeId, String fileName, ImportSummaryVO summary);
}
