package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.content.model.dto.MiniCardQueryDTO;
import com.card.learn.module.content.model.dto.MiniMajorDTO;
import com.card.learn.module.content.model.dto.MiniSubjectDTO;
import com.card.learn.module.content.model.enums.LearningStage;
import com.card.learn.module.content.model.vo.LearningStageVO;
import com.card.learn.module.system.model.dto.SprintConfigDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizMajor;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizMajorService;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.system.service.ISysConfigService;
import com.card.learn.module.content.service.MiniCatalogService;
import com.card.learn.common.util.IdParseUtil;
import com.card.learn.common.model.PageResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 小程序目录服务实现
 */
@Service
@RequiredArgsConstructor
public class MiniCatalogServiceImpl implements MiniCatalogService {

    private static final String AUDIT_APPROVED = "1";
    private static final String DATE_PATTERN = "yyyy-MM-dd";
    private static final int RECOMMEND_PER_SUBJECT = 2;

    private final IBizMajorService majorService;
    private final IBizSubjectService subjectService;
    private final IBizCardService cardService;
    private final IBizTagService tagService;
    private final IBizCardTagService cardTagService;
    private final IBizUserProgressService progressService;
    private final IBizStudyHistoryService studyHistoryService;
    private final ISysConfigService configService;

    @Override
    public List<LearningStageVO> listStages() {
        List<LearningStageVO> result = new ArrayList<LearningStageVO>();
        for (LearningStage stage : LearningStage.orderedList()) {
            result.add(new LearningStageVO(stage.getCode(), stage.getLabel(), stage.getSubtitle(), stage.getSortOrder()));
        }
        return result;
    }

    @Override
    public List<MiniMajorDTO> listMajors() {
        return listMajors(null);
    }

    @Override
    public List<MiniMajorDTO> listMajors(String stageCode) {
        boolean hasFilter = stageCode != null && !stageCode.trim().isEmpty();
        LearningStage filter = LearningStage.fromCode(stageCode);
        if (hasFilter && filter == null) {
            return Collections.emptyList();
        }
        List<BizMajor> majors;
        if (filter != null) {
            majors = majorService.lambdaQuery()
                    .eq(BizMajor::getStageCode, filter.getCode())
                    .orderByAsc(BizMajor::getSortOrder)
                    .orderByAsc(BizMajor::getMajorId)
                    .list();
        } else {
            majors = majorService.lambdaQuery()
                    .orderByAsc(BizMajor::getSortOrder)
                    .orderByAsc(BizMajor::getMajorId)
                    .list();
        }
        return majors.stream().map(m -> {
            MiniMajorDTO dto = new MiniMajorDTO();
            dto.setMajorId(m.getMajorId());
            dto.setMajorName(m.getMajorName());
            LearningStage stage = LearningStage.fromCodeOrDefault(m.getStageCode());
            dto.setStageCode(stage.getCode());
            dto.setStageName(m.getStageName() != null && !m.getStageName().trim().isEmpty() ? m.getStageName() : stage.getLabel());
            dto.setSortOrder(m.getSortOrder() != null ? m.getSortOrder() : stage.getSortOrder());
            dto.setDescription(m.getDescription());
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public List<MiniSubjectDTO> listSubjects(Long majorId) {
        List<BizSubject> subjects;
        if (majorId != null) {
            subjects = subjectService.lambdaQuery()
                    .eq(BizSubject::getMajorId, majorId)
                    .list();
        } else {
            subjects = subjectService.list();
        }
        return subjects.stream().map(s -> {
            MiniSubjectDTO dto = new MiniSubjectDTO();
            dto.setSubjectId(s.getSubjectId());
            dto.setMajorId(s.getMajorId());
            dto.setSubjectName(s.getSubjectName());
            dto.setIcon(s.getIcon());
            dto.setOrderNum(s.getOrderNum());
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public PageResultVO<MiniCardDTO> pageCards(MiniCardQueryDTO queryDTO) {
        final Long parsedUserId = IdParseUtil.parseLongOrNull(queryDTO.getUserId());

        LocalDateTime startDateTime = null;
        LocalDateTime endDateTime = null;
        String startDateParam = queryDTO.getStartDate();
        String endDateParam = queryDTO.getEndDate();
        if (startDateParam != null && !startDateParam.isEmpty()) {
            DateTimeFormatter dtf = DateTimeFormatter.ofPattern(DATE_PATTERN);
            startDateTime = LocalDate.parse(startDateParam, dtf).atStartOfDay();
            endDateTime = (endDateParam != null && !endDateParam.isEmpty())
                    ? LocalDate.parse(endDateParam, dtf).plusDays(1).atStartOfDay()
                    : startDateTime.plusDays(1);
        }

        Page<BizCard> page = cardService.selectMiniCards(
                queryDTO.getSubjectId(), queryDTO.getFrontContent(), parsedUserId,
                queryDTO.getStatus(), startDateTime, endDateTime,
                queryDTO.getPageNum(), queryDTO.getPageSize(), queryDTO.getChapterId());

        List<Long> cardIds = page.getRecords().stream()
                .map(BizCard::getCardId)
                .collect(Collectors.toList());

        Map<Long, List<String>> cardTagsMap = buildCardTagNames(cardIds);
        Map<Long, String> subjectNameMap = buildSubjectNameMap(page.getRecords());

        List<MiniCardDTO> cardDTOs = page.getRecords().stream().map(c -> {
            MiniCardDTO dto = new MiniCardDTO();
            dto.setCardId(c.getCardId());
            dto.setSubjectId(c.getSubjectId());
            dto.setSubjectName(subjectNameMap.get(c.getSubjectId()));
            dto.setChapterId(c.getChapterId());
            dto.setCardType(c.getCardType());
            dto.setClozeCount(com.card.learn.module.content.util.ClozeSyntaxUtil.countBlanks(c.getFrontContent()));
            dto.setFrontContent(c.getFrontContent());
            dto.setBackContent(c.getBackContent());
            dto.setDifficultyLevel(c.getDifficultyLevel());
            dto.setTags(cardTagsMap.get(c.getCardId()));
            return dto;
        }).collect(Collectors.toList());

        if (!cardIds.isEmpty()) {
            List<BizUserProgress> progressList = progressService.lambdaQuery()
                    .in(BizUserProgress::getCardId, cardIds)
                    .eq(parsedUserId != null, BizUserProgress::getUserId, parsedUserId)
                    .isNull(parsedUserId == null, BizUserProgress::getUserId)
                    .list();

            Map<Long, BizUserProgress> progressMap = progressList.stream()
                    .collect(Collectors.toMap(BizUserProgress::getCardId, p -> p, (p1, p2) -> p1));

            cardDTOs.forEach(dto -> {
                BizUserProgress progress = progressMap.get(dto.getCardId());
                if (progress != null) {
                    dto.setStatus(progress.getStatus() != null ? progress.getStatus() : 0);
                    dto.setUpdateTime(progress.getUpdateTime());
                }
            });

            Map<Long, LocalDateTime> lastStudyTimeMap = studyHistoryService.batchGetLastStudyTime(parsedUserId, cardIds);
            cardDTOs.forEach(dto -> dto.setLastStudyTime(lastStudyTimeMap.get(dto.getCardId())));
        }

        return new PageResultVO<>(cardDTOs, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public MiniCardDTO getCardDetail(Long cardId) {
        BizCard card = cardService.getById(cardId);
        if (card == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }

        String subjectName = null;
        if (card.getSubjectId() != null) {
            BizSubject subject = subjectService.getById(card.getSubjectId());
            if (subject != null) {
                subjectName = subject.getSubjectName();
            }
        }

        List<BizCardTag> cardTags = cardTagService.lambdaQuery()
                .eq(BizCardTag::getCardId, cardId)
                .list();

        List<String> tagNames = new ArrayList<>();
        if (!cardTags.isEmpty()) {
            List<Long> tagIds = cardTags.stream()
                    .map(BizCardTag::getTagId)
                    .collect(Collectors.toList());
            tagNames = tagService.listByIds(tagIds).stream()
                    .map(BizTag::getTagName)
                    .collect(Collectors.toList());
        }

        MiniCardDTO dto = new MiniCardDTO();
        dto.setCardId(card.getCardId());
        dto.setSubjectId(card.getSubjectId());
        dto.setSubjectName(subjectName);
        dto.setFrontContent(card.getFrontContent());
        dto.setBackContent(card.getBackContent());
        dto.setDifficultyLevel(card.getDifficultyLevel());
        dto.setTags(tagNames);
        return dto;
    }

    @Override
    public List<MiniCardDTO> listRecommendCards(Long majorId) {
        List<MiniCardDTO> recommendList = new ArrayList<>();

        List<BizSubject> subjects;
        if (majorId != null) {
            subjects = subjectService.lambdaQuery()
                    .eq(BizSubject::getMajorId, majorId)
                    .list();
        } else {
            subjects = subjectService.list();
        }

        for (BizSubject subject : subjects) {
            List<BizCard> cards = cardService.lambdaQuery()
                    .eq(BizCard::getSubjectId, subject.getSubjectId())
                    .and(w -> w.eq(BizCard::getAuditStatus, AUDIT_APPROVED).or().isNull(BizCard::getAuditStatus))
                    .list();

            if (cards.size() <= RECOMMEND_PER_SUBJECT) {
                for (BizCard card : cards) {
                    recommendList.add(toRecommendDTO(card, subject.getSubjectName()));
                }
            } else {
                Collections.shuffle(cards);
                for (int i = 0; i < RECOMMEND_PER_SUBJECT; i++) {
                    recommendList.add(toRecommendDTO(cards.get(i), subject.getSubjectName()));
                }
            }
        }
        return recommendList;
    }

    @Override
    public SprintConfigDTO getSprintConfig() {
        return configService.getSprintConfig();
    }

    /**
     * 构建推荐卡片 DTO
     */
    private MiniCardDTO toRecommendDTO(BizCard card, String subjectName) {
        MiniCardDTO dto = new MiniCardDTO();
        dto.setCardId(card.getCardId());
        dto.setSubjectId(card.getSubjectId());
        dto.setSubjectName(subjectName);
        dto.setFrontContent(card.getFrontContent());
        dto.setBackContent(card.getBackContent());
        dto.setDifficultyLevel(card.getDifficultyLevel());
        return dto;
    }

    /**
     * 批量构建卡片标签名称映射，避免逐卡查询
     */
    private Map<Long, List<String>> buildCardTagNames(List<Long> cardIds) {
        Map<Long, List<String>> cardTagsMap = new HashMap<>();
        if (cardIds.isEmpty()) {
            return cardTagsMap;
        }
        List<BizCardTag> cardTags = cardTagService.lambdaQuery()
                .in(BizCardTag::getCardId, cardIds)
                .list();
        if (cardTags.isEmpty()) {
            return cardTagsMap;
        }
        Set<Long> tagIds = cardTags.stream()
                .map(BizCardTag::getTagId)
                .collect(Collectors.toSet());
        if (tagIds.isEmpty()) {
            return cardTagsMap;
        }
        Map<Long, String> tagNameMap = tagService.listByIds(tagIds).stream()
                .collect(Collectors.toMap(BizTag::getTagId, BizTag::getTagName));
        cardTags.forEach(ct -> cardTagsMap
                .computeIfAbsent(ct.getCardId(), k -> new ArrayList<>())
                .add(tagNameMap.get(ct.getTagId())));
        return cardTagsMap;
    }

    /**
     * 批量构建科目名称映射
     */
    private Map<Long, String> buildSubjectNameMap(List<BizCard> cards) {
        Set<Long> subjectIds = cards.stream()
                .map(BizCard::getSubjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (subjectIds.isEmpty()) {
            return new HashMap<>();
        }
        return subjectService.listByIds(subjectIds).stream()
                .collect(Collectors.toMap(BizSubject::getSubjectId, BizSubject::getSubjectName));
    }
}
