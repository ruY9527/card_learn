package com.card.learn.module.question.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.question.converter.QuestionConverter;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionMaterialMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.mapper.BizUserQuestionStatMapper;
import com.card.learn.module.question.model.dto.QuestionOptionDTO;
import com.card.learn.module.question.model.dto.QuestionQueryDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.entity.BizQuestionMaterial;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import com.card.learn.module.question.model.entity.BizUserQuestionStat;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionUserStatVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 题库 VO 装配、批量聚合读取与参数规整支撑
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionHydrationSupport {

    public static final Set<String> REAL_EXAM_SOURCE_TYPES = new HashSet<String>(Arrays.asList(
            "UNIFIED_EXAM", "SCHOOL_EXAM"
    ));
    private static final Set<String> VALID_RELATION_ROLES = new HashSet<String>(Arrays.asList(
            "PRIMARY", "SECONDARY", "PREREQUISITE", "DISTRACTOR"
    ));

    private final BizQuestionSourceMapper sourceMapper;
    private final BizQuestionMaterialMapper materialMapper;
    private final BizQuestionMapper questionMapper;
    private final BizQuestionCardRelMapper cardRelMapper;
    private final BizUserQuestionStatMapper userStatMapper;
    private final QuestionConverter questionConverter;
    private final IBizCardService cardService;
    private final IBizSubjectService subjectService;
    private final IBizUserProgressService userProgressService;
    private final ObjectMapper objectMapper;

    public QuestionQueryDTO normalizeQuery(QuestionQueryDTO query, boolean learnerMode) {
        QuestionQueryDTO safe = new QuestionQueryDTO();
        if (query != null) {
            safe.setSubjectId(query.getSubjectId());
            safe.setChapterId(query.getChapterId());
            safe.setSourceId(query.getSourceId());
            safe.setSourceType(StringUtils.hasText(query.getSourceType())
                    ? query.getSourceType().trim().toUpperCase(Locale.ROOT) : null);
            safe.setSourceYear(query.getSourceYear());
            safe.setQuestionType(StringUtils.hasText(query.getQuestionType())
                    ? query.getQuestionType().trim().toUpperCase(Locale.ROOT) : null);
            safe.setDifficultyLevel(query.getDifficultyLevel());
            safe.setCardId(query.getCardId());
            safe.setKeyword(StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null);
            safe.setOnlyUnlinked(query.getOnlyUnlinked());
            safe.setUserFilter(StringUtils.hasText(query.getUserFilter())
                    ? query.getUserFilter().trim().toUpperCase(Locale.ROOT) : "ALL");
            safe.setMistakeReason(StringUtils.hasText(query.getMistakeReason())
                    ? query.getMistakeReason().trim().toUpperCase(Locale.ROOT) : null);
            safe.setParentQuestionId(query.getParentQuestionId());
            safe.setMaterialId(query.getMaterialId());
            safe.setStatus(query.getStatus());
            safe.setPageNum(query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum());
            safe.setPageSize(query.getPageSize() == null || query.getPageSize() < 1 ? 15 : Math.min(query.getPageSize(), 100));
        } else {
            safe.setPageNum(1);
            safe.setPageSize(15);
            safe.setUserFilter("ALL");
        }
        if (learnerMode) {
            safe.setStatus("0");
            safe.setOnlyUnlinked(null);
        }
        return safe;
    }

    public Page<QuestionVO> toQuestionVOPage(IPage<BizQuestion> rawPage, Long userId, boolean includePendingLinks) {
        Page<QuestionVO> voPage = new Page<QuestionVO>(rawPage.getCurrent(), rawPage.getSize(), rawPage.getTotal());
        voPage.setRecords(hydrateQuestions(rawPage.getRecords(), userId, includePendingLinks));
        return voPage;
    }

    public List<QuestionVO> hydrateQuestions(List<BizQuestion> entities, Long userId, boolean includePendingLinks) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> questionIds = new ArrayList<Long>(entities.size());
        Set<Long> sourceIds = new HashSet<Long>();
        Set<Long> materialIds = new HashSet<Long>();
        for (BizQuestion e : entities) {
            questionIds.add(e.getQuestionId());
            if (e.getSourceId() != null) {
                sourceIds.add(e.getSourceId());
            }
            if (e.getMaterialId() != null) {
                materialIds.add(e.getMaterialId());
            }
        }

        Map<Long, String> subjectMap = loadSubjectNameMap();
        Map<Long, BizQuestionSource> sourceMap = loadSourcesByIds(sourceIds);
        Map<Long, BizQuestionMaterial> materialMap = loadMaterialsByIds(materialIds);

        List<BizQuestionCardRel> allRels = cardRelMapper.selectByQuestionIds(questionIds, !includePendingLinks);
        List<QuestionCardLinkVO> allLinkVOs = hydrateCardLinks(allRels, userId, false);
        Map<Long, List<QuestionCardLinkVO>> linkMap = new HashMap<Long, List<QuestionCardLinkVO>>();
        for (QuestionCardLinkVO linkVO : allLinkVOs) {
            List<QuestionCardLinkVO> bucket = linkMap.get(linkVO.getQuestionId());
            if (bucket == null) {
                bucket = new ArrayList<QuestionCardLinkVO>();
                linkMap.put(linkVO.getQuestionId(), bucket);
            }
            bucket.add(linkVO);
        }

        Map<Long, QuestionUserStatVO> statMap = loadUserStatsMap(userId, questionIds);

        List<QuestionVO> result = new ArrayList<QuestionVO>(entities.size());
        for (BizQuestion e : entities) {
            QuestionVO vo = questionConverter.toQuestionVO(e);
            vo.setSubjectName(subjectMap.get(e.getSubjectId()));
            if (e.getSourceId() != null && sourceMap.containsKey(e.getSourceId())) {
                BizQuestionSource src = sourceMap.get(e.getSourceId());
                vo.setSourceName(src.getSourceName());
                vo.setSourceType(src.getSourceType());
                vo.setOrganization(src.getOrganization());
                vo.setEditionOrRegion(src.getEditionOrRegion());
                vo.setAuthorityLevel(src.getAuthorityLevel());
                if (vo.getSourceYear() == null) {
                    vo.setSourceYear(src.getExamYear());
                }
            }
            if (e.getMaterialId() != null && materialMap.containsKey(e.getMaterialId())) {
                BizQuestionMaterial mat = materialMap.get(e.getMaterialId());
                vo.setMaterialTitle(mat.getTitle());
                vo.setMaterialType(mat.getMaterialType());
                vo.setMaterialContent(mat.getMaterialContent());
            }
            vo.setOptions(parseOptionsJson(e.getOptionsJson()));
            List<QuestionCardLinkVO> links = linkMap.get(e.getQuestionId());
            vo.setCardLinks(links != null ? links : Collections.<QuestionCardLinkVO>emptyList());
            vo.setUserStat(statMap.get(e.getQuestionId()));
            result.add(vo);
        }
        return result;
    }

    public List<QuestionCardLinkVO> hydrateCardLinks(List<BizQuestionCardRel> rels, Long userId, boolean includeQuestionStem) {
        if (rels == null || rels.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> cardIds = new HashSet<Long>();
        Set<Long> questionIds = new HashSet<Long>();
        for (BizQuestionCardRel rel : rels) {
            if (rel.getCardId() != null) {
                cardIds.add(rel.getCardId());
            }
            if (includeQuestionStem && rel.getQuestionId() != null) {
                questionIds.add(rel.getQuestionId());
            }
        }

        Map<Long, BizCard> cardMap = new HashMap<Long, BizCard>();
        if (!cardIds.isEmpty()) {
            List<BizCard> cards = cardService.listByIds(cardIds);
            if (cards != null) {
                for (BizCard c : cards) {
                    cardMap.put(c.getCardId(), c);
                }
            }
        }

        Map<Long, String> questionStemMap = new HashMap<Long, String>();
        if (includeQuestionStem && !questionIds.isEmpty()) {
            List<BizQuestion> questions = questionMapper.selectBatchIds(questionIds);
            if (questions != null) {
                for (BizQuestion q : questions) {
                    questionStemMap.put(q.getQuestionId(), q.getStem());
                }
            }
        }

        Map<Long, Integer> masteryMap = new HashMap<Long, Integer>();
        if (userId != null && !cardIds.isEmpty()) {
            List<BizUserProgress> progresses = userProgressService.list(
                    new LambdaQueryWrapper<BizUserProgress>()
                            .eq(BizUserProgress::getUserId, userId)
                            .in(BizUserProgress::getCardId, cardIds));
            if (progresses != null) {
                for (BizUserProgress p : progresses) {
                    masteryMap.put(p.getCardId(), p.getStatus());
                }
            }
        }

        Map<Long, String> subjectMap = loadSubjectNameMap();
        List<QuestionCardLinkVO> result = new ArrayList<QuestionCardLinkVO>(rels.size());
        for (BizQuestionCardRel rel : rels) {
            QuestionCardLinkVO vo = questionConverter.toCardLinkVO(rel);
            if (includeQuestionStem) {
                vo.setQuestionStem(questionStemMap.get(rel.getQuestionId()));
            }
            BizCard card = cardMap.get(rel.getCardId());
            if (card != null) {
                vo.setCardFront(card.getFrontContent());
                vo.setCardBack(card.getBackContent());
                vo.setCardType(card.getCardType());
                vo.setSubjectId(card.getSubjectId());
                vo.setSubjectName(subjectMap.get(card.getSubjectId()));
                vo.setCardDifficulty(card.getDifficultyLevel());
            }
            if (userId != null) {
                vo.setUserMasteryStatus(masteryMap.getOrDefault(rel.getCardId(), 0));
            }
            result.add(vo);
        }
        return result;
    }

    public Map<Long, String> loadSubjectNameMap() {
        List<BizSubject> subjects = subjectService.list();
        Map<Long, String> map = new HashMap<Long, String>();
        if (subjects != null) {
            for (BizSubject s : subjects) {
                map.put(s.getSubjectId(), s.getSubjectName());
            }
        }
        return map;
    }

    public Map<Long, BizQuestionSource> loadSourcesByIds(Set<Long> sourceIds) {
        if (sourceIds == null || sourceIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizQuestionSource> list = sourceMapper.selectBatchIds(sourceIds);
        Map<Long, BizQuestionSource> map = new HashMap<Long, BizQuestionSource>();
        if (list != null) {
            for (BizQuestionSource s : list) {
                map.put(s.getSourceId(), s);
            }
        }
        return map;
    }

    public Map<Long, BizQuestionMaterial> loadMaterialsByIds(Set<Long> materialIds) {
        if (materialIds == null || materialIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizQuestionMaterial> list = materialMapper.selectBatchIds(materialIds);
        Map<Long, BizQuestionMaterial> map = new HashMap<Long, BizQuestionMaterial>();
        if (list != null) {
            for (BizQuestionMaterial m : list) {
                map.put(m.getMaterialId(), m);
            }
        }
        return map;
    }

    public Map<Long, Integer> loadSourceQuestionCounts() {
        return toCountMap(sourceMapper.countQuestionsGroupBySource(), "sourceId");
    }

    public Map<Long, Integer> loadMaterialQuestionCounts() {
        return toCountMap(questionMapper.countQuestionsGroupByMaterial(), "materialId");
    }

    public String resolveOptionsJson(QuestionSaveDTO dto) {
        if (dto.getOptions() != null && !dto.getOptions().isEmpty()) {
            try {
                return objectMapper.writeValueAsString(dto.getOptions());
            } catch (Exception e) {
                throw new BusinessException("选项序列化失败");
            }
        }
        if (StringUtils.hasText(dto.getOptionsJson())) {
            return dto.getOptionsJson().trim();
        }
        return null;
    }

    public List<QuestionOptionDTO> parseOptionsJson(String optionsJson) {
        if (!StringUtils.hasText(optionsJson)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(optionsJson, new TypeReference<List<QuestionOptionDTO>>() {
            });
        } catch (Exception ex) {
            log.debug("Failed to parse optionsJson: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    public String normalizeRole(String role) {
        if (!StringUtils.hasText(role)) {
            return "PRIMARY";
        }
        String r = role.trim().toUpperCase(Locale.ROOT);
        if (!VALID_RELATION_ROLES.contains(r)) {
            throw new BusinessException("不支持的题卡关联角色：" + role);
        }
        return r;
    }

    public String normalizeOptionKey(String optionKey) {
        return StringUtils.hasText(optionKey) ? optionKey.trim().toUpperCase(Locale.ROOT) : "";
    }

    private Map<Long, QuestionUserStatVO> loadUserStatsMap(Long userId, List<Long> questionIds) {
        if (userId == null || questionIds == null || questionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizUserQuestionStat> stats = userStatMapper.selectList(
                new LambdaQueryWrapper<BizUserQuestionStat>()
                        .eq(BizUserQuestionStat::getUserId, userId)
                        .in(BizUserQuestionStat::getQuestionId, questionIds));
        Map<Long, QuestionUserStatVO> map = new HashMap<Long, QuestionUserStatVO>();
        if (stats != null) {
            for (BizUserQuestionStat stat : stats) {
                map.put(stat.getQuestionId(), questionConverter.toUserStatVO(stat));
            }
        }
        return map;
    }

    private Map<Long, Integer> toCountMap(List<Map<String, Object>> rows, String keyCol) {
        Map<Long, Integer> map = new HashMap<Long, Integer>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object id = row.get(keyCol);
                Object cnt = row.get("cnt");
                if (id != null && cnt != null) {
                    map.put(Long.valueOf(id.toString()), Integer.valueOf(cnt.toString()));
                }
            }
        }
        return map;
    }
}
