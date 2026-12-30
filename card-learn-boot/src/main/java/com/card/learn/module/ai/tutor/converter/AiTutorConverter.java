package com.card.learn.module.ai.tutor.converter;

import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorSession;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * AI 私教会话与消息对象转换器（MapStruct 编译期生成，零反射）
 */
@Mapper(componentModel = "spring")
public interface AiTutorConverter {

    AiTutorConverter INSTANCE = Mappers.getMapper(AiTutorConverter.class);

    @Mapping(target = "messageCount", defaultValue = "0")
    TutorSessionVO toSessionVO(BizAiTutorSession entity);

    @Mapping(target = "ragSources", source = "ragSources")
    @Mapping(target = "tokenUsed", source = "entity.tokenUsed", defaultValue = "0")
    TutorMessageVO toMessageVO(BizAiTutorMessage entity, List<AiCompanionVO.RagSourceVO> ragSources);
}
