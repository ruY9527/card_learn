package com.card.learn.module.ai.tutor.service;

import com.card.learn.module.ai.tutor.model.dto.TutorMessageSendDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionCreateDTO;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorReplyVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;

import java.util.List;

/**
 * AI 多轮苏格拉底私教服务（v3.0）
 */
public interface IAiTutorService {

    List<TutorSessionVO> listSessions(Long userId);

    TutorSessionVO createSession(Long userId, TutorSessionCreateDTO dto);

    List<TutorMessageVO> listMessages(Long userId, Long sessionId);

    TutorReplyVO sendMessage(Long userId, Long sessionId, TutorMessageSendDTO dto);

    void deleteSession(Long userId, Long sessionId);
}
