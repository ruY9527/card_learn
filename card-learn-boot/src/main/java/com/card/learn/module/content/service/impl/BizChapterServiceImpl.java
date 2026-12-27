package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.model.dto.ChapterAssignDTO;
import com.card.learn.module.content.model.dto.ChapterAutoMatchDTO;
import com.card.learn.module.content.model.dto.ChapterDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.ChapterAutoMatchVO;
import com.card.learn.module.content.model.vo.ChapterStatVO;
import com.card.learn.module.content.model.vo.ChapterTreeVO;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizChapterService;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.content.support.ChapterTreeBuilder;
import com.card.learn.module.content.support.ChapterAutoMatchHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 章节目录树服务实现
 */
@Service
@RequiredArgsConstructor
public class BizChapterServiceImpl implements IBizChapterService {

    private static final long ROOT = 0L;

    private final BizChapterMapper chapterMapper;

    private final IBizCardService cardService;

    private final IBizCardTagService cardTagService;

    private final IBizTagService tagService;

    @Override
    public List<BizChapter> searchChapters(String keyword, Long subjectId, int limit) {
        if (limit <= 0) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<BizChapter> wrapper = new LambdaQueryWrapper<BizChapter>()
                .select(BizChapter::getChapterId, BizChapter::getSubjectId,
                        BizChapter::getChapterName, BizChapter::getDescription)
                .eq(subjectId != null, BizChapter::getSubjectId, subjectId)
                .like(BizChapter::getChapterName, keyword)
                .orderByAsc(BizChapter::getOrderNum);
        return chapterMapper.selectPage(new Page<BizChapter>(1, limit), wrapper).getRecords();
    }

    @Override
    public List<ChapterTreeVO> tree(Long subjectId, Long userId) {
        if (subjectId == null) {
            return Collections.emptyList();
        }
        List<BizChapter> chapters = chapterMapper.selectList(Wrappers.<BizChapter>lambdaQuery()
                .eq(BizChapter::getSubjectId, subjectId)
                .orderByAsc(BizChapter::getOrderNum)
                .orderByAsc(BizChapter::getChapterId));
        List<ChapterStatVO> stats = chapterMapper.selectChapterStats(userId == null ? -1L : userId);
        return ChapterTreeBuilder.build(chapters, stats);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createChapter(ChapterDTO dto, Long userId) {
        BizChapter chapter = new BizChapter();
        applyDto(chapter, dto);
        chapter.setDelFlag("0");
        chapter.setCreateBy(userId);
        chapter.setUpdateBy(userId);
        chapter.setCreateTime(LocalDateTime.now());
        chapterMapper.insert(chapter);
        return chapter.getChapterId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateChapter(ChapterDTO dto, Long userId) {
        BizChapter chapter = requireChapter(dto.getChapterId());
        applyDto(chapter, dto);
        chapter.setUpdateBy(userId);
        chapterMapper.updateById(chapter);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChapter(Long chapterId) {
        requireChapter(chapterId);
        Long childCount = chapterMapper.selectCount(Wrappers.<BizChapter>lambdaQuery()
                .eq(BizChapter::getParentId, chapterId));
        if (childCount != null && childCount > 0) {
            throw new BusinessException(AppMessages.CHAPTER_HAS_CHILDREN);
        }
        // 只解绑卡片，绝不误删卡片
        chapterMapper.clearCardsChapter(chapterId);
        chapterMapper.deleteById(chapterId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int assignCards(ChapterAssignDTO dto) {
        requireChapter(dto.getChapterId());
        if (CollectionUtils.isEmpty(dto.getCardIds())) {
            return 0;
        }
        return cardService.lambdaUpdate()
                .in(BizCard::getCardId, dto.getCardIds())
                .set(BizCard::getChapterId, dto.getChapterId())
                .update() ? dto.getCardIds().size() : 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ChapterAutoMatchVO> autoMatch(ChapterAutoMatchDTO dto) {
        boolean dryRun = dto.getDryRun() == null || dto.getDryRun();
        List<BizChapter> chapters = chapterMapper.selectList(Wrappers.<BizChapter>lambdaQuery()
                .eq(BizChapter::getSubjectId, dto.getSubjectId())
                .orderByAsc(BizChapter::getOrderNum));
        List<BizCard> cards = cardService.lambdaQuery()
                .eq(BizCard::getSubjectId, dto.getSubjectId())
                .eq(BizCard::getDelFlag, "0")
                .isNull(BizCard::getChapterId)
                .list();
        if (chapters.isEmpty() || cards.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, List<String>> tagsByCard = loadTagNames(cards);
        List<ChapterAutoMatchVO> suggestions = ChapterAutoMatchHelper.match(chapters, cards, tagsByCard, dryRun);
        if (!dryRun) {
            for (ChapterAutoMatchVO vo : suggestions) {
                cardService.lambdaUpdate()
                        .eq(BizCard::getCardId, vo.getCardId())
                        .set(BizCard::getChapterId, vo.getSuggestedChapterId())
                        .update();
            }
        }
        return suggestions;
    }

    private BizChapter requireChapter(Long chapterId) {
        BizChapter chapter = chapterId == null ? null : chapterMapper.selectById(chapterId);
        if (chapter == null || !"0".equals(chapter.getDelFlag())) {
            throw new BusinessException(AppMessages.CHAPTER_NOT_FOUND);
        }
        return chapter;
    }

    private void applyDto(BizChapter chapter, ChapterDTO dto) {
        chapter.setSubjectId(dto.getSubjectId());
        chapter.setParentId(dto.getParentId() == null ? ROOT : dto.getParentId());
        chapter.setChapterName(dto.getChapterName());
        chapter.setOrderNum(dto.getOrderNum() == null ? 0 : dto.getOrderNum());
        chapter.setDescription(dto.getDescription());
    }

    private Map<Long, List<String>> loadTagNames(List<BizCard> cards) {
        List<Long> cardIds = new ArrayList<Long>();
        for (BizCard card : cards) {
            cardIds.add(card.getCardId());
        }
        Map<Long, List<String>> result = new HashMap<Long, List<String>>();
        List<BizCardTag> relations = cardTagService.lambdaQuery().in(BizCardTag::getCardId, cardIds).list();
        if (CollectionUtils.isEmpty(relations)) {
            return result;
        }
        Set<Long> tagIds = new HashSet<Long>();
        for (BizCardTag relation : relations) {
            if (relation.getTagId() != null) {
                tagIds.add(relation.getTagId());
            }
        }
        Map<Long, String> names = new HashMap<Long, String>();
        if (!tagIds.isEmpty()) {
            for (BizTag tag : tagService.listByIds(new ArrayList<Long>(tagIds))) {
                names.put(tag.getTagId(), tag.getTagName());
            }
        }
        for (BizCardTag relation : relations) {
            String name = names.get(relation.getTagId());
            if (name != null) {
                List<String> list = result.get(relation.getCardId());
                if (list == null) {
                    list = new ArrayList<String>();
                    result.put(relation.getCardId(), list);
                }
                list.add(name);
            }
        }
        return result;
    }

}
