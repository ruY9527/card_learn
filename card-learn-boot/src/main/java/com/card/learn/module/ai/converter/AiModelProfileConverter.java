package com.card.learn.module.ai.converter;

import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.model.entity.BizAiModelProfile;
import com.card.learn.module.ai.model.vo.AiModelProfileVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.factory.Mappers;

/**
 * AI 模型档案对象转换器（MapStruct 编译期生成，严格区分管理端视图与学习端脱敏视图）
 */
@Mapper(componentModel = "spring")
public interface AiModelProfileConverter {

    AiModelProfileConverter INSTANCE = Mappers.getMapper(AiModelProfileConverter.class);

    @Mapping(target = "supportsStream", source = "supportsStream", qualifiedByName = "flagToBool")
    @Mapping(target = "allowLearnerSelect", source = "allowLearnerSelect", qualifiedByName = "flagToBool")
    @Mapping(target = "default", source = "isDefault", qualifiedByName = "flagToBool")
    @Mapping(target = "enabled", source = "enabled", qualifiedByName = "flagToBool")
    @Mapping(target = "apiKeyMasked", source = "apiKey", qualifiedByName = "maskApiKey")
    @Mapping(target = "apiKeyConfigured", source = "apiKey", qualifiedByName = "hasApiKey")
    AiModelProfileVO toAdminVO(BizAiModelProfile entity);

    @Mapping(target = "supportsStream", source = "supportsStream", qualifiedByName = "flagToBool")
    @Mapping(target = "allowLearnerSelect", source = "allowLearnerSelect", qualifiedByName = "flagToBool")
    @Mapping(target = "default", source = "isDefault", qualifiedByName = "flagToBool")
    @Mapping(target = "enabled", source = "enabled", qualifiedByName = "flagToBool")
    @Mapping(target = "baseUrl", ignore = true)
    @Mapping(target = "apiKeyMasked", ignore = true)
    @Mapping(target = "apiKeyConfigured", ignore = true)
    @Mapping(target = "inputPricePer1m", ignore = true)
    @Mapping(target = "outputPricePer1m", ignore = true)
    AiModelProfileVO toLearnerVO(BizAiModelProfile entity);

    @Named("flagToBool")
    default boolean flagToBool(Integer flag) {
        return Integer.valueOf(1).equals(flag);
    }

    @Named("maskApiKey")
    default String maskApiKey(String apiKey) {
        return LlmRuntimeConfig.maskApiKey(apiKey);
    }

    @Named("hasApiKey")
    default boolean hasApiKey(String apiKey) {
        return apiKey != null && !apiKey.trim().isEmpty();
    }
}
