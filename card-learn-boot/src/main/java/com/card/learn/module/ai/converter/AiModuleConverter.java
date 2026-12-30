package com.card.learn.module.ai.converter;

import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.model.dto.AiUsageRecordDTO;
import com.card.learn.module.ai.model.entity.BizAiFeynmanRecord;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiConfigVO;
import com.card.learn.module.ai.model.vo.FeynmanRecordVO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardDraft;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.factory.Mappers;

/**
 * AI 模块通用对象转换器（配置视图、费曼记录、调用日志与卡片落库映射）
 */
@Mapper(componentModel = "spring")
public interface AiModuleConverter {

    AiModuleConverter INSTANCE = Mappers.getMapper(AiModuleConverter.class);

    @Mapping(target = "apiKey", source = "maskedApiKey")
    @Mapping(target = "apiKeyConfigured", source = "apiKey", qualifiedByName = "hasText")
    AiConfigVO toConfigVO(LlmRuntimeConfig config);

    FeynmanRecordVO toFeynmanVO(BizAiFeynmanRecord record);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", source = "userId", defaultValue = "0L")
    @Mapping(target = "scene", source = "scene", defaultValue = "UNKNOWN")
    @Mapping(target = "promptTokens", source = "promptTokens", defaultValue = "0")
    @Mapping(target = "completionTokens", source = "completionTokens", defaultValue = "0")
    @Mapping(target = "totalTokens", source = "totalTokens", defaultValue = "0")
    @Mapping(target = "latencyMs", source = "latencyMs", defaultValue = "0")
    @Mapping(target = "cacheHit", source = "cacheHit", qualifiedByName = "boolToFlagFalseDefault")
    @Mapping(target = "fallbackUsed", source = "fallbackUsed", qualifiedByName = "boolToFlagFalseDefault")
    @Mapping(target = "success", source = "success", qualifiedByName = "boolToFlagTrueDefault")
    @Mapping(target = "errorMsg", source = "errorMsg", qualifiedByName = "truncateError")
    @Mapping(target = "createTime", ignore = true)
    BizAiUsageLog toUsageLog(AiUsageRecordDTO record);

    @Mapping(target = "subjectId", source = "subjectId")
    BizCard toPublishedCard(AiCardDTO dto, Long subjectId);

    @Mapping(target = "subjectId", source = "subjectId")
    @Mapping(target = "createBy", source = "createBy")
    @Mapping(target = "auditStatus", constant = "0")
    @Mapping(target = "tagIds", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    BizCardDraft toDraftCard(AiCardDTO dto, Long subjectId, Long createBy);

    @Named("hasText")
    default boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    @Named("boolToFlagFalseDefault")
    default Integer boolToFlagFalseDefault(Boolean value) {
        return Boolean.TRUE.equals(value) ? 1 : 0;
    }

    @Named("boolToFlagTrueDefault")
    default Integer boolToFlagTrueDefault(Boolean value) {
        return value == null || value ? 1 : 0;
    }

    @Named("truncateError")
    default String truncateError(String errorMsg) {
        if (errorMsg == null) {
            return null;
        }
        return errorMsg.length() > 250 ? errorMsg.substring(0, 250) : errorMsg;
    }
}
