package com.card.learn.module.learning.converter;

import com.card.learn.common.constant.CardType;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.entity.BizRoadmapMilestone;
import com.card.learn.module.learning.model.entity.BizStudyRoadmap;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.FocusSummaryVO;
import com.card.learn.module.learning.model.vo.LearningProfileVO;
import com.card.learn.module.learning.model.vo.PlazaDeckVO;
import com.card.learn.module.learning.model.vo.QuizItemVO;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;
import com.card.learn.module.learning.model.vo.UnifiedSearchVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.util.List;

/**
 * 学习中心视图对象转换器（卡组广场、个人卡组、复习画像、快测与全局搜索）
 */
@Mapper(componentModel = "spring", imports = {BigDecimal.class, CardType.class})
public interface LearningViewConverter {

    LearningViewConverter INSTANCE = Mappers.getMapper(LearningViewConverter.class);

    @Mapping(target = "ownerId", source = "userId")
    @Mapping(target = "cloneCount", source = "cloneCount", defaultValue = "0")
    @Mapping(target = "subscriberCount", source = "subscriberCount", defaultValue = "0")
    @Mapping(target = "ratingAvg", expression = "java(deck.getRatingAvg() == null ? BigDecimal.ZERO : deck.getRatingAvg())")
    @Mapping(target = "ratingCount", source = "ratingCount", defaultValue = "0")
    @Mapping(target = "contentVersion", source = "contentVersion", defaultValue = "1")
    @Mapping(target = "hotScore", ignore = true)
    @Mapping(target = "subscribed", ignore = true)
    @Mapping(target = "syncedVersion", ignore = true)
    @Mapping(target = "myRating", ignore = true)
    @Mapping(target = "hasUpdate", ignore = true)
    PlazaDeckVO toPlazaDeckVO(BizUserDeck deck);

    @Mapping(target = "cloneCount", source = "deck.cloneCount", defaultValue = "0")
    @Mapping(target = "cardCount", source = "cardCount")
    @Mapping(target = "masteredCount", constant = "0")
    UserDeckVO toUserDeckVO(BizUserDeck deck, int cardCount);

    LearningProfileVO toLearningProfileVO(BizUserLearningProfile profile);

    @Mapping(target = "seqNo", source = "seqNo")
    @Mapping(target = "cardType", expression = "java(CardType.fromCode(card.getCardType()).getCode())")
    QuizItemVO toQuizItemVO(BizCard card, int seqNo);

    UnifiedSearchVO.CardHit toCardHit(BizCard card);

    UnifiedSearchVO.ChapterHit toChapterHit(BizChapter chapter);

    @Mapping(target = "paperTitle", source = "paperTitle")
    UnifiedSearchVO.QuestionHit toSafeQuestionHit(BizExamQuestion question, String paperTitle);

    FocusSummaryVO.SessionItem toFocusSessionItem(BizFocusSession session);

    List<FocusSummaryVO.SessionItem> toFocusSessionItemList(List<BizFocusSession> sessions);

    @Mapping(target = "daysToExam", ignore = true)
    @Mapping(target = "subjectIds", ignore = true)
    @Mapping(target = "totalTargetCards", ignore = true)
    @Mapping(target = "totalCompletedCards", ignore = true)
    @Mapping(target = "completionRatePercent", ignore = true)
    @Mapping(target = "behindCards", ignore = true)
    @Mapping(target = "paceStatus", ignore = true)
    @Mapping(target = "overloaded", ignore = true)
    @Mapping(target = "suggestedDailyNewCards", ignore = true)
    @Mapping(target = "milestones", ignore = true)
    RoadmapDetailVO toRoadmapDetailBase(BizStudyRoadmap roadmap);

    @Mapping(target = "subjectName", source = "subjectName")
    @Mapping(target = "targetCards", source = "targetCards")
    @Mapping(target = "completedCards", source = "completedCards")
    @Mapping(target = "status", source = "status")
    RoadmapDetailVO.MilestoneVO toMilestoneVO(
            BizRoadmapMilestone milestone,
            String subjectName,
            int targetCards,
            int completedCards,
            String status);
}
