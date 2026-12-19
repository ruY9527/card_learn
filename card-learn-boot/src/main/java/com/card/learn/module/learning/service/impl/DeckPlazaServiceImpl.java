package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.mapper.BizDeckSubscriptionMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.model.entity.BizDeckSubscription;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.vo.PlazaDeckVO;
import com.card.learn.module.learning.plaza.DeckPlazaScorer;
import com.card.learn.module.learning.service.IDeckPlazaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 共享卡组广场与订阅增量同步服务实现（v2.1）
 */
@Service
@RequiredArgsConstructor
public class DeckPlazaServiceImpl implements IDeckPlazaService {

    private final BizUserDeckMapper deckMapper;
    private final BizDeckSubscriptionMapper subscriptionMapper;

    @Override
    public List<PlazaDeckVO> listPlazaDecks(Long userId, Long subjectId, String keyword, String sortBy) {
        LambdaQueryWrapper<BizUserDeck> qw = new LambdaQueryWrapper<BizUserDeck>()
                .eq(BizUserDeck::getIsPublic, 1);
        if (subjectId != null) {
            qw.eq(BizUserDeck::getSubjectId, subjectId);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.like(BizUserDeck::getDeckName, keyword.trim());
        }
        List<BizUserDeck> decks = deckMapper.selectList(qw);
        Map<Long, BizDeckSubscription> subMap = loadSubscriptionMap(userId);
        List<PlazaDeckVO> result = new ArrayList<PlazaDeckVO>(decks.size());
        for (BizUserDeck d : decks) {
            result.add(toVO(d, subMap.get(d.getDeckId())));
        }
        String sort = sortBy == null ? "hot" : sortBy.trim().toLowerCase();
        result.sort(new Comparator<PlazaDeckVO>() {
            @Override
            public int compare(PlazaDeckVO a, PlazaDeckVO b) {
                if ("rating".equals(sort)) {
                    BigDecimal ra = a.getRatingAvg() == null ? BigDecimal.ZERO : a.getRatingAvg();
                    BigDecimal rb = b.getRatingAvg() == null ? BigDecimal.ZERO : b.getRatingAvg();
                    return rb.compareTo(ra);
                }
                if ("latest".equals(sort)) {
                    LocalDateTime ta = a.getUpdateTime();
                    LocalDateTime tb = b.getUpdateTime();
                    if (ta == null && tb == null) {
                        return 0;
                    }
                    if (ta == null) {
                        return 1;
                    }
                    if (tb == null) {
                        return -1;
                    }
                    return tb.compareTo(ta);
                }
                return Double.compare(b.getHotScore(), a.getHotScore());
            }
        });
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleSubscribe(Long userId, Long deckId) {
        requireUser(userId);
        BizUserDeck deck = requirePublicDeck(deckId);
        BizDeckSubscription existing = findSubscription(userId, deckId);
        boolean subscribed;
        int curSubs = deck.getSubscriberCount() == null ? 0 : deck.getSubscriberCount();
        if (existing == null) {
            BizDeckSubscription sub = new BizDeckSubscription();
            sub.setUserId(userId);
            sub.setDeckId(deckId);
            sub.setSyncedVersion(deck.getContentVersion() == null ? 1 : deck.getContentVersion());
            sub.setLastSyncedAt(LocalDateTime.now());
            sub.setCreateTime(LocalDateTime.now());
            subscriptionMapper.insert(sub);
            deck.setSubscriberCount(curSubs + 1);
            subscribed = true;
        } else {
            subscriptionMapper.deleteById(existing.getId());
            deck.setSubscriberCount(Math.max(0, curSubs - 1));
            subscribed = false;
        }
        deckMapper.updateById(deck);
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("subscribed", subscribed);
        resp.put("subscriberCount", deck.getSubscriberCount());
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlazaDeckVO rateDeck(Long userId, Long deckId, Integer rating) {
        requireUser(userId);
        BizUserDeck deck = requirePublicDeck(deckId);
        int clamped = DeckPlazaScorer.clampRating(rating);
        BizDeckSubscription sub = findSubscription(userId, deckId);
        Integer prevRating = sub == null ? null : sub.getRating();
        int curCount = deck.getRatingCount() == null ? 0 : deck.getRatingCount();
        BigDecimal nextAvg = DeckPlazaScorer.recomputeAverage(deck.getRatingAvg(), curCount, prevRating, clamped);
        deck.setRatingAvg(nextAvg);
        if (prevRating == null) {
            deck.setRatingCount(curCount + 1);
        }
        deckMapper.updateById(deck);
        if (sub == null) {
            sub = new BizDeckSubscription();
            sub.setUserId(userId);
            sub.setDeckId(deckId);
            sub.setSyncedVersion(deck.getContentVersion() == null ? 1 : deck.getContentVersion());
            sub.setRating(clamped);
            sub.setCreateTime(LocalDateTime.now());
            subscriptionMapper.insert(sub);
        } else {
            sub.setRating(clamped);
            subscriptionMapper.updateById(sub);
        }
        return toVO(deck, sub);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> syncSubscription(Long userId, Long deckId) {
        requireUser(userId);
        BizUserDeck deck = requirePublicDeck(deckId);
        BizDeckSubscription sub = findSubscription(userId, deckId);
        if (sub == null) {
            throw new BusinessException("请先订阅该卡组");
        }
        int latest = deck.getContentVersion() == null ? 1 : deck.getContentVersion();
        int before = sub.getSyncedVersion() == null ? 0 : sub.getSyncedVersion();
        sub.setSyncedVersion(latest);
        sub.setLastSyncedAt(LocalDateTime.now());
        subscriptionMapper.updateById(sub);
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("updated", latest > before);
        resp.put("syncedVersion", latest);
        resp.put("previousVersion", before);
        return resp;
    }

    @Override
    public List<PlazaDeckVO> listMySubscriptions(Long userId) {
        requireUser(userId);
        List<BizDeckSubscription> subs = subscriptionMapper.selectList(
                new LambdaQueryWrapper<BizDeckSubscription>()
                        .eq(BizDeckSubscription::getUserId, userId)
                        .orderByDesc(BizDeckSubscription::getCreateTime));
        List<PlazaDeckVO> result = new ArrayList<PlazaDeckVO>(subs.size());
        for (BizDeckSubscription s : subs) {
            BizUserDeck d = deckMapper.selectById(s.getDeckId());
            if (d != null && Integer.valueOf(1).equals(d.getIsPublic())) {
                result.add(toVO(d, s));
            }
        }
        return result;
    }

    private BizUserDeck requirePublicDeck(Long deckId) {
        BizUserDeck deck = deckMapper.selectById(deckId);
        if (deck == null || !Integer.valueOf(1).equals(deck.getIsPublic())) {
            throw new BusinessException("公开卡组不存在");
        }
        return deck;
    }

    private BizDeckSubscription findSubscription(Long userId, Long deckId) {
        return subscriptionMapper.selectOne(new LambdaQueryWrapper<BizDeckSubscription>()
                .eq(BizDeckSubscription::getUserId, userId)
                .eq(BizDeckSubscription::getDeckId, deckId));
    }

    private Map<Long, BizDeckSubscription> loadSubscriptionMap(Long userId) {
        Map<Long, BizDeckSubscription> map = new HashMap<Long, BizDeckSubscription>();
        if (userId == null) {
            return map;
        }
        List<BizDeckSubscription> list = subscriptionMapper.selectList(
                new LambdaQueryWrapper<BizDeckSubscription>().eq(BizDeckSubscription::getUserId, userId));
        for (BizDeckSubscription s : list) {
            map.put(s.getDeckId(), s);
        }
        return map;
    }

    private PlazaDeckVO toVO(BizUserDeck d, BizDeckSubscription s) {
        PlazaDeckVO vo = new PlazaDeckVO();
        vo.setDeckId(d.getDeckId());
        vo.setOwnerId(d.getUserId());
        vo.setSubjectId(d.getSubjectId());
        vo.setDeckName(d.getDeckName());
        vo.setDescription(d.getDescription());
        vo.setCoverTheme(d.getCoverTheme());
        vo.setShareCode(d.getShareCode());
        vo.setCloneCount(d.getCloneCount() == null ? 0 : d.getCloneCount());
        vo.setSubscriberCount(d.getSubscriberCount() == null ? 0 : d.getSubscriberCount());
        vo.setRatingAvg(d.getRatingAvg() == null ? BigDecimal.ZERO : d.getRatingAvg());
        vo.setRatingCount(d.getRatingCount() == null ? 0 : d.getRatingCount());
        int latest = d.getContentVersion() == null ? 1 : d.getContentVersion();
        vo.setContentVersion(latest);
        vo.setHotScore(DeckPlazaScorer.computeHotScore(
                vo.getCloneCount(), vo.getSubscriberCount(), vo.getRatingAvg(), vo.getRatingCount()));
        vo.setSubscribed(s != null);
        if (s != null) {
            int synced = s.getSyncedVersion() == null ? 0 : s.getSyncedVersion();
            vo.setSyncedVersion(synced);
            vo.setMyRating(s.getRating());
            vo.setHasUpdate(latest > synced);
        }
        vo.setUpdateTime(d.getUpdateTime());
        return vo;
    }

    private void requireUser(Long userId) {
        com.card.learn.common.util.Preconditions.requireUser(userId);
    }
}
