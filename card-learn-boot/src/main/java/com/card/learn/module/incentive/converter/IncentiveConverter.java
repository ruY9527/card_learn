package com.card.learn.module.incentive.converter;

import com.card.learn.module.incentive.model.dto.StreakInfoDTO;
import com.card.learn.module.incentive.model.entity.BizLearningStreak;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 学习激励模块对象转换器（MapStruct 编译期生成）
 */
@Mapper(componentModel = "spring")
public interface IncentiveConverter {

    IncentiveConverter INSTANCE = Mappers.getMapper(IncentiveConverter.class);

    StreakInfoDTO toStreakInfoDTO(BizLearningStreak streak);
}
