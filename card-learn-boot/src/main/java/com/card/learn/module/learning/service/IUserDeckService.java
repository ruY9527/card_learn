package com.card.learn.module.learning.service;

import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.learning.model.dto.DeckCardDTO;
import com.card.learn.module.learning.model.dto.DeckFromFavoritesDTO;
import com.card.learn.module.learning.model.dto.DeckFromWrongBookDTO;
import com.card.learn.module.learning.model.dto.UserDeckDTO;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.DeckImportTextResultVO;
import com.card.learn.module.learning.model.vo.DeckShareVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;

import java.util.List;

/**
 * 用户自定义卡组服务
 */
public interface IUserDeckService {

    List<UserDeckVO> list(Long userId);

    UserDeckVO create(Long userId, UserDeckDTO dto);

    void update(Long userId, UserDeckDTO dto);

    void delete(Long userId, Long deckId);

    List<DeckCardVO> listCards(Long userId, Long deckId);

    int addCards(Long userId, DeckCardDTO dto);

    int removeCards(Long userId, Long deckId, List<Long> cardIds);

    /** 分享码预览（仅公开卡组） */
    DeckShareVO previewShare(Long userId, String shareCode);

    /** 一键克隆公开卡组，仅复制已审核卡片 */
    UserDeckVO clone(Long userId, String shareCode);

    /** 将本人当前错题一键打包生成私密专项卡组（v3.9） */
    UserDeckVO createFromWrongBook(Long userId, DeckFromWrongBookDTO dto);

    /** 将本人收藏夹一键打包生成私密专项卡组（v4.0） */
    UserDeckVO createFromFavorites(Long userId, DeckFromFavoritesDTO dto);

    /** 将源卡组卡片去重合并入目标卡组（v4.5，严格校验本人归属与 500 上限） */
    UserDeckVO mergeDecks(Long userId, Long targetDeckId, Long sourceDeckId);

    /** 一键移出本卡组中当前用户已掌握的卡片（v4.6，不删除卡片本体与进度） */
    UserDeckVO pruneMastered(Long userId, Long deckId);

    /** 将本人已交卷模考中的错题一键打包为私密专项卡组（v4.7） */
    UserDeckVO createFromExamAttempt(Long userId, Long attemptId);

    /** 将解析后的文本卡片批处理入库并加入指定卡组（v5.1） */
    DeckImportTextResultVO importParsedCards(Long userId, Long deckId, String detectedFormat,
                                             List<ImportCardItem> items, List<String> parseErrors,
                                             Long subjectId, boolean skipDuplicates);
}
