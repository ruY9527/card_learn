package com.card.learn.module.ai.discussion.converter;

import com.card.learn.module.ai.discussion.model.dto.DiscussionParticipantDTO;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionMessage;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionSession;
import com.card.learn.module.ai.discussion.model.vo.DiscussionMessageVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionSessionVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 多 AI 自主协同圆桌对象转换器（MapStruct 编译期生成，零反射）
 */
@Mapper(componentModel = "spring")
public interface AiDiscussionConverter {

    AiDiscussionConverter INSTANCE = Mappers.getMapper(AiDiscussionConverter.class);

    @Mapping(target = "participants", source = "participants")
    @Mapping(target = "totalTokens", source = "entity.totalTokens", defaultValue = "0")
    DiscussionSessionVO toSessionVO(BizAiDiscussionSession entity, List<DiscussionParticipantDTO> participants);

    @Mapping(target = "tokenUsed", defaultValue = "0")
    @Mapping(target = "latencyMs", defaultValue = "0")
    DiscussionMessageVO toMessageVO(BizAiDiscussionMessage entity);

    List<DiscussionMessageVO> toMessageVOList(List<BizAiDiscussionMessage> entities);
}
