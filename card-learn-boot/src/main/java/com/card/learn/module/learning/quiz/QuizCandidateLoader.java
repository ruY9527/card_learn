package com.card.learn.module.learning.quiz;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.common.constant.QuizMode;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.mapper.BizCardMapper;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.support.ChapterQuerySupport;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.dto.QuizStartDTO;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.entity.BizUserFavorite;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 组卷候选池装载器：按模式从数据库取候选卡片，供纯策略引擎选择。
 */
@Component
@RequiredArgsConstructor
public class QuizCandidateLoader {

    private static final long FAVORITE_DECK_ID = -1L;

    private static final int MAX_CANDIDATES = 100;

    private final BizCardMapper cardMapper;

    private final WrongBookMapper wrongBookMapper;

    private final BizUserProgressMapper progressMapper;

    private final BizUserDeckCardMapper deckCardMapper;

    private final BizUserDeckMapper deckMapper;

    private final BizUserFavoriteMapper favoriteMapper;

    private final ChapterQuerySupport chapterSupport;

    /** 装载四种策略所需的候选池 */
    public QuizCandidatePool load(Long userId, QuizMode mode, QuizStartDTO dto) {
        QuizCandidatePool pool = new QuizCandidatePool();
        pool.setWeakCards(loadWrongCards(userId, dto));
        pool.setLowProficiencyCards(loadLowProficiency(userId, dto.getSubjectId()));
        if (mode == QuizMode.CHAPTER) {
            pool.setChapterCards(loadChapterCards(dto));
        } else if (mode == QuizMode.DECK) {
            pool.setDeckCards(loadDeckCards(userId, dto));
        }
        pool.setRandomCards(loadRandomCards(dto));
        return pool;
    }

    private List<BizCard> loadWrongCards(Long userId, QuizStartDTO dto) {
        Page<WrongCardVO> page = wrongBookMapper.selectWrongCards(
                new Page<WrongCardVO>(1, MAX_CANDIDATES), userId,
                dto.getSubjectId(), modeChapterId(dto), "failStreak");
        if (page == null || CollectionUtils.isEmpty(page.getRecords())) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<Long>();
        for (WrongCardVO vo : page.getRecords()) {
            ids.add(vo.getCardId());
        }
        return cardMapper.selectBatchIds(ids);
    }

    private List<BizCard> loadLowProficiency(Long userId, Long subjectId) {
        List<BizUserProgress> progressList = progressMapper.selectList(
                Wrappers.<BizUserProgress>lambdaQuery()
                        .eq(BizUserProgress::getUserId, userId)
                        .in(BizUserProgress::getStatus, 0, 1)
                        .orderByDesc(BizUserProgress::getFailStreak)
                        .last("LIMIT " + MAX_CANDIDATES));
        if (CollectionUtils.isEmpty(progressList)) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<Long>();
        for (BizUserProgress progress : progressList) {
            ids.add(progress.getCardId());
        }
        List<BizCard> cards = cardMapper.selectBatchIds(ids);
        if (subjectId == null || cards == null) {
            return cards == null ? Collections.<BizCard>emptyList() : cards;
        }
        List<BizCard> filtered = new ArrayList<BizCard>();
        for (BizCard card : cards) {
            if (card != null && subjectId.equals(card.getSubjectId())) {
                filtered.add(card);
            }
        }
        return filtered;
    }

    private List<BizCard> loadChapterCards(QuizStartDTO dto) {
        Long chapterId = dto.getChapterId();
        if (chapterId == null) {
            return loadRandomCards(dto);
        }
        List<Long> chapterIds = chapterSupport.descendantIds(dto.getSubjectId(), chapterId);
        if (chapterIds.isEmpty()) {
            return Collections.emptyList();
        }
        return cardMapper.selectList(Wrappers.<BizCard>lambdaQuery()
                .in(BizCard::getChapterId, chapterIds)
                .eq(dto.getSubjectId() != null, BizCard::getSubjectId, dto.getSubjectId())
                .eq(BizCard::getDelFlag, "0")
                .and(w -> w.isNull(BizCard::getAuditStatus)
                        .or().eq(BizCard::getAuditStatus, CardAuditStatus.APPROVED.getCode()))
                .last("LIMIT " + MAX_CANDIDATES));
    }

    private List<BizCard> loadDeckCards(Long userId, QuizStartDTO dto) {
        Long deckId = dto.getDeckId();
        if (deckId == null) {
            return Collections.emptyList();
        }
        List<Long> cardIds = new ArrayList<Long>();
        if (deckId != null && deckId.longValue() == FAVORITE_DECK_ID) {
            List<BizUserFavorite> favorites = favoriteMapper.selectList(
                    Wrappers.<BizUserFavorite>lambdaQuery()
                            .eq(BizUserFavorite::getUserId, userId)
                            .last("LIMIT " + MAX_CANDIDATES));
            for (BizUserFavorite favorite : favorites) {
                cardIds.add(favorite.getCardId());
            }
        } else {
            BizUserDeck deck = deckMapper.selectById(deckId);
            if (deck == null || !"0".equals(deck.getDelFlag())) {
                throw new BusinessException(AppMessages.DECK_NOT_FOUND);
            }
            if (!userId.equals(deck.getUserId())) {
                throw new BusinessException(AppMessages.DECK_NO_PERMISSION);
            }
            List<BizUserDeckCard> links = deckCardMapper.selectList(
                    Wrappers.<BizUserDeckCard>lambdaQuery()
                            .eq(BizUserDeckCard::getDeckId, deckId)
                            .orderByAsc(BizUserDeckCard::getSortOrder));
            for (BizUserDeckCard link : links) {
                cardIds.add(link.getCardId());
            }
        }
        if (cardIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<BizCard> cards = cardMapper.selectBatchIds(cardIds);
        List<BizCard> approved = new ArrayList<BizCard>();
        if (cards != null) {
            for (BizCard card : cards) {
                if (card != null && (card.getAuditStatus() == null
                        || CardAuditStatus.isApproved(card.getAuditStatus()))) {
                    approved.add(card);
                }
            }
        }
        return approved;
    }

    private List<BizCard> loadRandomCards(QuizStartDTO dto) {
        return cardMapper.selectList(Wrappers.<BizCard>lambdaQuery()
                .eq(dto.getSubjectId() != null, BizCard::getSubjectId, dto.getSubjectId())
                .eq(BizCard::getDelFlag, "0")
                .and(w -> w.isNull(BizCard::getAuditStatus)
                        .or().eq(BizCard::getAuditStatus, CardAuditStatus.APPROVED.getCode()))
                .last("LIMIT " + MAX_CANDIDATES));
    }

    private Long modeChapterId(QuizStartDTO dto) {
        return dto.getChapterId();
    }
}
