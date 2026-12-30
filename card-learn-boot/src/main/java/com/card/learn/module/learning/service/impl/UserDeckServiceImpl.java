package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.constant.StudyStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.dto.DeckCardDTO;
import com.card.learn.module.learning.model.dto.DeckFromFavoritesDTO;
import com.card.learn.module.learning.model.dto.DeckFromWrongBookDTO;
import com.card.learn.module.learning.model.dto.UserDeckDTO;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.DeckImportTextResultVO;
import com.card.learn.module.learning.model.vo.DeckShareVO;
import com.card.learn.module.learning.model.vo.FavoriteCardVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.service.IUserDeckService;
import com.card.learn.module.learning.support.ShareCodeGenerator;
import com.card.learn.module.learning.support.UserDeckPackSupport;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户自定义卡组服务实现（含归属权校验与公开分享克隆）
 */
@Service
@RequiredArgsConstructor
public class UserDeckServiceImpl implements IUserDeckService {

    private static final int MAX_CARDS_PER_DECK = UserDeckPackSupport.MAX_CARDS_PER_DECK;

    private final BizUserDeckMapper deckMapper;

    private final BizUserDeckCardMapper deckCardMapper;

    private final WrongBookMapper wrongBookMapper;

    private final BizUserFavoriteMapper favoriteMapper;

    private ILearnPlatformConfigService platformConfigService;

    @Autowired(required = false)
    public void setPlatformConfigService(ILearnPlatformConfigService platformConfigService) {
        this.platformConfigService = platformConfigService;
    }

    private final BizExamAttemptMapper examAttemptMapper;

    private final BizExamAnswerMapper examAnswerMapper;

    private final BizExamQuestionMapper examQuestionMapper;

    private final UserDeckPackSupport packSupport;

    @Override
    public List<UserDeckVO> list(Long userId) {
        requireUser(userId);
        return deckMapper.selectDecksWithStats(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO create(Long userId, UserDeckDTO dto) {
        requireUser(userId);
        packSupport.checkDeckLimit(userId);
        BizUserDeck deck = new BizUserDeck();
        applyDto(deck, dto);
        deck.setUserId(userId);
        deck.setDelFlag("0");
        deck.setCloneCount(0);
        deckMapper.insert(deck);
        return packSupport.toVO(deck, 0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long userId, UserDeckDTO dto) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, dto == null ? null : dto.getDeckId());
        applyDto(deck, dto);
        deckMapper.updateById(deck);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long deckId) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, deckId);
        deckCardMapper.delete(Wrappers.<BizUserDeckCard>lambdaQuery()
                .eq(BizUserDeckCard::getDeckId, deck.getDeckId()));
        deckMapper.deleteById(deck.getDeckId());
    }

    @Override
    public List<DeckCardVO> listCards(Long userId, Long deckId) {
        requireUser(userId);
        requireOwnedDeck(userId, deckId);
        List<DeckCardVO> cards = deckCardMapper.selectDeckCards(deckId, userId, null);
        fillClozeCount(cards);
        return cards;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int addCards(Long userId, DeckCardDTO dto) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, dto == null ? null : dto.getDeckId());
        List<Long> requested = packSupport.distinctIds(dto.getCardIds());
        if (requested.isEmpty()) {
            return 0;
        }
        int existingCount = deckCardMapper.countByDeck(deck.getDeckId());
        if (existingCount + requested.size() > MAX_CARDS_PER_DECK) {
            throw new BusinessException(AppMessages.DECK_CARD_LIMIT_EXCEEDED);
        }
        return packSupport.appendApprovedCards(deck.getDeckId(), requested);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int removeCards(Long userId, Long deckId, List<Long> cardIds) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, deckId);
        List<Long> ids = packSupport.distinctIds(cardIds);
        if (ids.isEmpty()) {
            return 0;
        }
        return deckCardMapper.delete(Wrappers.<BizUserDeckCard>lambdaQuery()
                .eq(BizUserDeckCard::getDeckId, deck.getDeckId())
                .in(BizUserDeckCard::getCardId, ids));
    }

    @Override
    public DeckShareVO previewShare(Long userId, String shareCode) {
        requireUser(userId);
        BizUserDeck deck = requirePublicDeck(shareCode);
        DeckShareVO vo = new DeckShareVO();
        vo.setDeckId(deck.getDeckId());
        vo.setDeckName(deck.getDeckName());
        vo.setDescription(deck.getDescription());
        vo.setCoverTheme(deck.getCoverTheme());
        vo.setCloneCount(deck.getCloneCount() == null ? 0 : deck.getCloneCount());
        vo.setCardCount(deckCardMapper.countByDeck(deck.getDeckId()));
        List<DeckCardVO> samples = deckCardMapper.selectDeckCards(deck.getDeckId(), userId, 10);
        fillClozeCount(samples);
        vo.setSampleCards(samples);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO clone(Long userId, String shareCode) {
        requireUser(userId);
        packSupport.checkDeckLimit(userId);
        BizUserDeck source = requirePublicDeck(shareCode);

        BizUserDeck copy = new BizUserDeck();
        copy.setUserId(userId);
        copy.setDeckName(packSupport.abbreviate(source.getDeckName() + "（克隆）", 64));
        copy.setDescription(source.getDescription());
        copy.setCoverTheme(source.getCoverTheme());
        copy.setIsPublic(0);
        copy.setShareCode(null);
        copy.setCloneCount(0);
        copy.setDelFlag("0");
        deckMapper.insert(copy);

        int copied = packSupport.copyApprovedCards(source.getDeckId(), source.getUserId(), copy.getDeckId());
        deckMapper.incrementCloneCount(source.getDeckId());
        return packSupport.toVO(copy, copied);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO createFromWrongBook(Long userId, DeckFromWrongBookDTO dto) {
        requireUser(userId);
        Long subjectId = dto == null ? null : dto.getSubjectId();
        int maxCards = packSupport.clampLimit(dto == null ? null : dto.getLimit());
        Page<WrongCardVO> page = wrongBookMapper.selectWrongCards(
                new Page<WrongCardVO>(1, maxCards), userId, subjectId, null, "failStreak");
        List<WrongCardVO> wrongCards = page == null ? null : page.getRecords();
        List<Long> rawIds = new ArrayList<Long>();
        if (!CollectionUtils.isEmpty(wrongCards)) {
            for (WrongCardVO wc : wrongCards) {
                if (wc != null && wc.getCardId() != null) {
                    rawIds.add(wc.getCardId());
                }
            }
        }
        return packSupport.pack(userId, rawIds, dto == null ? null : dto.getLimit(),
                "错题专项复习卡组", "由错题本一键打包生成，共 ",
                "当前没有可打包的错题卡片", dto == null ? null : dto.getDeckName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO createFromFavorites(Long userId, DeckFromFavoritesDTO dto) {
        requireUser(userId);
        Long subjectId = dto == null ? null : dto.getSubjectId();
        int maxCards = packSupport.clampLimit(dto == null ? null : dto.getLimit());
        Page<FavoriteCardVO> page = favoriteMapper.selectFavoritePage(
                new Page<FavoriteCardVO>(1, maxCards), userId, subjectId);
        List<FavoriteCardVO> favorites = page == null ? null : page.getRecords();
        List<Long> rawIds = new ArrayList<Long>();
        if (!CollectionUtils.isEmpty(favorites)) {
            for (FavoriteCardVO fc : favorites) {
                if (fc != null && fc.getCardId() != null) {
                    rawIds.add(fc.getCardId());
                }
            }
        }
        return packSupport.pack(userId, rawIds, dto == null ? null : dto.getLimit(),
                "收藏专项卡组", "由收藏夹一键打包生成，共 ",
                "当前没有可打包的收藏卡片", dto == null ? null : dto.getDeckName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO mergeDecks(Long userId, Long targetDeckId, Long sourceDeckId) {
        requireUser(userId);
        if (targetDeckId != null && targetDeckId.equals(sourceDeckId)) {
            throw new BusinessException("不能将卡组合并到自身");
        }
        BizUserDeck target = requireOwnedDeck(userId, targetDeckId);
        BizUserDeck source = requireOwnedDeck(userId, sourceDeckId);

        List<DeckCardVO> sourceCards = deckCardMapper.selectDeckCards(source.getDeckId(), userId, null);
        List<Long> sourceIds = new ArrayList<Long>();
        if (!CollectionUtils.isEmpty(sourceCards)) {
            for (DeckCardVO item : sourceCards) {
                if (item != null && item.getCardId() != null) {
                    sourceIds.add(item.getCardId());
                }
            }
        }
        int existingCount = deckCardMapper.countByDeck(target.getDeckId());
        if (!sourceIds.isEmpty()) {
            List<BizUserDeckCard> existingLinks = deckCardMapper.selectList(
                    Wrappers.<BizUserDeckCard>lambdaQuery()
                            .eq(BizUserDeckCard::getDeckId, target.getDeckId()));
            java.util.Set<Long> existingSet = new java.util.HashSet<Long>();
            for (BizUserDeckCard link : existingLinks) {
                if (link != null && link.getCardId() != null) {
                    existingSet.add(link.getCardId());
                }
            }
            List<Long> toAdd = new ArrayList<Long>();
            for (Long cid : packSupport.distinctIds(sourceIds)) {
                if (!existingSet.contains(cid)) {
                    toAdd.add(cid);
                }
            }
            if (existingCount + toAdd.size() > MAX_CARDS_PER_DECK) {
                throw new BusinessException(AppMessages.DECK_CARD_LIMIT_EXCEEDED);
            }
            int order = deckCardMapper.maxSortOrder(target.getDeckId());
            for (Long cid : toAdd) {
                BizUserDeckCard rel = new BizUserDeckCard();
                rel.setDeckId(target.getDeckId());
                rel.setCardId(cid);
                rel.setSortOrder(++order);
                deckCardMapper.insert(rel);
            }
            existingCount += toAdd.size();
        }
        return packSupport.toVO(target, existingCount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO pruneMastered(Long userId, Long deckId) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, deckId);
        List<DeckCardVO> cards = deckCardMapper.selectDeckCards(deck.getDeckId(), userId, null);
        List<Long> masteredIds = new ArrayList<Long>();
        int totalCount = 0;
        if (!CollectionUtils.isEmpty(cards)) {
            for (DeckCardVO card : cards) {
                if (card == null || card.getCardId() == null) {
                    continue;
                }
                totalCount++;
                if (Integer.valueOf(StudyStatus.MASTERED.getCode()).equals(card.getStatus())) {
                    masteredIds.add(card.getCardId());
                }
            }
        }
        int removed = 0;
        if (!masteredIds.isEmpty()) {
            removed = deckCardMapper.delete(Wrappers.<BizUserDeckCard>lambdaQuery()
                    .eq(BizUserDeckCard::getDeckId, deck.getDeckId())
                    .in(BizUserDeckCard::getCardId, masteredIds));
        }
        return packSupport.toVO(deck, Math.max(0, totalCount - removed));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO createFromExamAttempt(Long userId, Long attemptId) {
        requireUser(userId);
        if (attemptId == null) {
            throw new BusinessException("模考记录不存在");
        }
        BizExamAttempt attempt = examAttemptMapper.selectById(attemptId);
        if (attempt == null) {
            throw new BusinessException("模考记录不存在");
        }
        if (!userId.equals(attempt.getUserId())) {
            throw new BusinessException("无权访问他人的模考记录");
        }
        if (!ExamAttemptStatus.SUBMITTED.getCode().equals(attempt.getStatus())) {
            throw new BusinessException("仅已交卷的模考记录支持错题打包");
        }
        List<BizExamAnswer> wrongAnswers = examAnswerMapper.selectList(
                Wrappers.<BizExamAnswer>lambdaQuery()
                        .eq(BizExamAnswer::getAttemptId, attemptId)
                        .eq(BizExamAnswer::getIsCorrect, 0));
        List<Long> qIds = new ArrayList<Long>();
        if (!CollectionUtils.isEmpty(wrongAnswers)) {
            for (BizExamAnswer ans : wrongAnswers) {
                if (ans != null && ans.getQuestionId() != null) {
                    qIds.add(ans.getQuestionId());
                }
            }
        }
        List<Long> cardIds = new ArrayList<Long>();
        if (!qIds.isEmpty()) {
            List<BizExamQuestion> questions = examQuestionMapper.selectBatchIds(qIds);
            if (!CollectionUtils.isEmpty(questions)) {
                for (BizExamQuestion q : questions) {
                    if (q != null && q.getRelatedCardId() != null) {
                        cardIds.add(q.getRelatedCardId());
                    }
                }
            }
        }
        return packSupport.pack(userId, cardIds, null,
                "模考错题专项卡组 #" + attemptId, "由模考 #" + attemptId + " 错题一键打包，共 ",
                "本次模考没有已关联闪卡的错题可打包", null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DeckImportTextResultVO importParsedCards(Long userId, Long deckId, String detectedFormat,
                                                    List<ImportCardItem> items, List<String> parseErrors,
                                                    Long subjectId, boolean skipDuplicates) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, deckId);
        return packSupport.importParsedCards(
                userId, deck.getDeckId(), detectedFormat, items, parseErrors, subjectId, skipDuplicates);
    }

    private BizUserDeck requirePublicDeck(String shareCode) {
        if (!ShareCodeGenerator.isValid(shareCode)) {
            throw new BusinessException(AppMessages.SHARE_CODE_INVALID);
        }
        BizUserDeck deck = deckMapper.selectByShareCode(shareCode);
        if (deck == null) {
            throw new BusinessException(AppMessages.SHARE_CODE_INVALID);
        }
        if (deck.getIsPublic() == null || deck.getIsPublic() != 1) {
            throw new BusinessException(AppMessages.DECK_NOT_PUBLIC);
        }
        return deck;
    }

    private BizUserDeck requireOwnedDeck(Long userId, Long deckId) {
        BizUserDeck deck = deckId == null ? null : deckMapper.selectById(deckId);
        if (deck == null || !"0".equals(deck.getDelFlag())) {
            throw new BusinessException(AppMessages.DECK_NOT_FOUND);
        }
        if (!userId.equals(deck.getUserId())) {
            throw new BusinessException(AppMessages.DECK_NO_PERMISSION);
        }
        return deck;
    }

    private void applyDto(BizUserDeck deck, UserDeckDTO dto) {
        if (dto == null) {
            throw new BusinessException(AppMessages.DECK_NOT_FOUND);
        }
        deck.setDeckName(dto.getDeckName());
        deck.setDescription(dto.getDescription());
        deck.setCoverTheme(dto.getCoverTheme() == null ? "indigo" : dto.getCoverTheme());
        boolean publicDeck = dto.getIsPublic() != null && dto.getIsPublic() == 1;
        if (publicDeck && platformConfigService != null && platformConfigService.getConfig() != null
                && platformConfigService.getConfig().getCommunity() != null
                && !platformConfigService.getConfig().getCommunity().isAllowPublicDeck()) {
            throw new BusinessException("管理员暂未开放用户公开卡组到广场");
        }
        deck.setIsPublic(publicDeck ? 1 : 0);
        if (publicDeck && !ShareCodeGenerator.isValid(deck.getShareCode())) {
            deck.setShareCode(generateUniqueCode());
        }
        if (!publicDeck) {
            deck.setShareCode(null);
        }
    }

    private String generateUniqueCode() {
        for (int i = 0; i < 10; i++) {
            String code = ShareCodeGenerator.generate();
            if (deckMapper.selectByShareCode(code) == null) {
                return code;
            }
        }
        throw new BusinessException("分享码生成失败，请稍后重试");
    }

    private void fillClozeCount(List<DeckCardVO> cards) {
        if (CollectionUtils.isEmpty(cards)) {
            return;
        }
        for (DeckCardVO card : cards) {
            card.setClozeCount(ClozeSyntaxUtil.countBlanks(card.getFrontContent()));
        }
    }

    private void requireUser(Long userId) {
        com.card.learn.common.util.Preconditions.requireUser(userId);
    }
}
