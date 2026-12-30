package com.card.learn.module.ai.discussion.service;

import com.card.learn.module.ai.discussion.model.dto.ArenaCompareDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionCreateDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionInterjectDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionToCardsDTO;
import com.card.learn.module.ai.discussion.model.vo.ArenaCompareVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionDetailVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionSessionVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionToCardsVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionTurnResultVO;

import java.util.List;

/**
 * v7.0 多 AI 自主协同圆桌对话 & 双模型竞技场服务
 */
public interface IAiDiscussionService {

    List<DiscussionSessionVO> listSessions(Long userId);

    DiscussionDetailVO createSession(Long userId, DiscussionCreateDTO dto);

    DiscussionDetailVO getSessionDetail(Long userId, Long discussionId);

    DiscussionTurnResultVO nextTurn(Long userId, Long discussionId);

    DiscussionDetailVO interject(Long userId, Long discussionId, DiscussionInterjectDTO dto);

    DiscussionSessionVO summarize(Long userId, Long discussionId);

    DiscussionToCardsVO extractCards(Long userId, Long discussionId, DiscussionToCardsDTO dto);

    void deleteSession(Long userId, Long discussionId);

    ArenaCompareVO compareArena(Long userId, ArenaCompareDTO dto);
}
