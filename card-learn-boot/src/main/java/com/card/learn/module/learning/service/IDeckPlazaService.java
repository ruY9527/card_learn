package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.vo.PlazaDeckVO;

import java.util.List;
import java.util.Map;

/**
 * 共享卡组广场与订阅增量同步服务（v2.1）
 */
public interface IDeckPlazaService {

    List<PlazaDeckVO> listPlazaDecks(Long userId, Long subjectId, String keyword, String sortBy);

    Map<String, Object> toggleSubscribe(Long userId, Long deckId);

    PlazaDeckVO rateDeck(Long userId, Long deckId, Integer rating);

    Map<String, Object> syncSubscription(Long userId, Long deckId);

    List<PlazaDeckVO> listMySubscriptions(Long userId);
}
