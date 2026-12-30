package com.card.learn.module.content.converter;

import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.content.model.dto.MiniMajorDTO;
import com.card.learn.module.content.model.dto.MiniSubjectDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;
import com.card.learn.module.content.model.entity.BizMajor;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.vo.CardResourceVO;
import com.card.learn.module.content.model.vo.ChapterTreeVO;
import com.card.learn.module.content.model.vo.KnowledgeGraphVO;
import com.card.learn.module.content.model.vo.UrlPreviewVO;
import com.card.learn.module.content.util.CardResourceUrlUtil;
import com.card.learn.module.content.util.SafeUrlFetcher;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 内容与知识图谱模块对象转换器（MapStruct 编译期生成）
 */
@Mapper(componentModel = "spring", imports = {CardResourceUrlUtil.class})
public interface ContentConverter {

    ContentConverter INSTANCE = Mappers.getMapper(ContentConverter.class);

    @Mapping(target = "jumpUrl", expression = "java(CardResourceUrlUtil.buildJumpUrl(entity.getUrl(), entity.getPlatform(), entity.getStartSeconds()))")
    @Mapping(target = "embedUrl", expression = "java(CardResourceUrlUtil.buildEmbedUrl(entity.getUrl(), entity.getPlatform(), entity.getStartSeconds()))")
    @Mapping(target = "editable", source = "editable")
    CardResourceVO toCardResourceVO(BizCardResource entity, boolean editable);

    CardResourceDTO toCardResourceDTO(BizCardResource entity);

    List<CardResourceDTO> toCardResourceDTOList(List<BizCardResource> entities);

    @Mapping(target = "jumpUrl", expression = "java(CardResourceUrlUtil.buildJumpUrl(fetched.getUrl(), fetched.getPlatform(), fetched.getStartSeconds()))")
    @Mapping(target = "embedUrl", expression = "java(CardResourceUrlUtil.buildEmbedUrl(fetched.getUrl(), fetched.getPlatform(), fetched.getStartSeconds()))")
    @Mapping(target = "fetchStatus", source = "status")
    @Mapping(target = "fetchMessage", source = "message")
    UrlPreviewVO toUrlPreviewVO(SafeUrlFetcher.FetchResult fetched);

    KnowledgeGraphVO.GraphEdgeVO toGraphEdgeVO(BizKnowledgeEdge entity);

    @Mapping(target = "parentId", source = "parentId", defaultValue = "0L")
    @Mapping(target = "totalCards", ignore = true)
    @Mapping(target = "masteredCards", ignore = true)
    @Mapping(target = "dueCards", ignore = true)
    @Mapping(target = "masteryRate", ignore = true)
    @Mapping(target = "children", ignore = true)
    ChapterTreeVO toChapterTreeNode(BizChapter chapter);

    @Mapping(target = "stageCode", ignore = true)
    @Mapping(target = "stageName", ignore = true)
    @Mapping(target = "sortOrder", ignore = true)
    MiniMajorDTO toMiniMajorDTO(BizMajor major);

    MiniSubjectDTO toMiniSubjectDTO(BizSubject subject);

    List<MiniSubjectDTO> toMiniSubjectDTOList(List<BizSubject> subjects);

    @Mapping(target = "subjectName", source = "subjectName")
    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "lastStudyTime", ignore = true)
    @Mapping(target = "clozeCount", ignore = true)
    MiniCardDTO toMiniCardDTO(BizCard card, String subjectName);
}
