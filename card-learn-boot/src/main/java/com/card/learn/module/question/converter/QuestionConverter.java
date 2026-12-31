package com.card.learn.module.question.converter;

import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.entity.BizQuestionMaterial;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import com.card.learn.module.question.model.entity.BizUserQuestionStat;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionMaterialVO;
import com.card.learn.module.question.model.vo.QuestionSourceVO;
import com.card.learn.module.question.model.vo.QuestionUserStatVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * 题库领域 MapStruct 转换器（v7.2）
 */
@Mapper(componentModel = "spring")
public interface QuestionConverter {

    @Mapping(target = "subjectName", ignore = true)
    @Mapping(target = "questionCount", ignore = true)
    QuestionSourceVO toSourceVO(BizQuestionSource entity);

    @Mapping(target = "subjectName", ignore = true)
    @Mapping(target = "sourceName", ignore = true)
    @Mapping(target = "questionCount", ignore = true)
    QuestionMaterialVO toMaterialVO(BizQuestionMaterial entity);

    @Mapping(target = "questionStem", ignore = true)
    @Mapping(target = "cardFront", ignore = true)
    @Mapping(target = "cardBack", ignore = true)
    @Mapping(target = "cardType", ignore = true)
    @Mapping(target = "subjectId", ignore = true)
    @Mapping(target = "subjectName", ignore = true)
    @Mapping(target = "cardDifficulty", ignore = true)
    @Mapping(target = "userMasteryStatus", ignore = true)
    QuestionCardLinkVO toCardLinkVO(BizQuestionCardRel entity);

    QuestionUserStatVO toUserStatVO(BizUserQuestionStat entity);

    @Mapping(target = "subjectName", ignore = true)
    @Mapping(target = "sourceName", ignore = true)
    @Mapping(target = "sourceType", ignore = true)
    @Mapping(target = "organization", ignore = true)
    @Mapping(target = "editionOrRegion", ignore = true)
    @Mapping(target = "authorityLevel", ignore = true)
    @Mapping(target = "materialTitle", ignore = true)
    @Mapping(target = "materialType", ignore = true)
    @Mapping(target = "materialContent", ignore = true)
    @Mapping(target = "options", ignore = true)
    @Mapping(target = "cardLinks", ignore = true)
    @Mapping(target = "userStat", ignore = true)
    QuestionVO toQuestionVO(BizQuestion entity);
}
