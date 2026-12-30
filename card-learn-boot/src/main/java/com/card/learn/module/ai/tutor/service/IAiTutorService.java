package com.card.learn.module.ai.tutor.service;

import com.card.learn.module.ai.tutor.model.dto.TutorMessageSendDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionCreateDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionSettingsDTO;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorReplyVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI 多轮苏格拉底私教服务（v3.0 + v7.0 三级上下文/切换模型/SSE 流式）
 */
public interface IAiTutorService {

    List<TutorSessionVO> listSessions(Long userId);

    TutorSessionVO createSession(Long userId, TutorSessionCreateDTO dto);

    List<TutorMessageVO> listMessages(Long userId, Long sessionId);

    TutorReplyVO sendMessage(Long userId, Long sessionId, TutorMessageSendDTO dto);

    /** v7.0 SSE 流式追问 */
    SseEmitter streamMessage(Long userId, Long sessionId, TutorMessageSendDTO dto);

    /** v7.0 会话中途无损切换模型 / 模式 / 标题 */
    TutorSessionVO updateSessionSettings(Long userId, Long sessionId, TutorSessionSettingsDTO dto);

    /** v7.0 手动触发 L2 滚动上下文摘要压缩 */
    TutorSessionVO summarizeSession(Long userId, Long sessionId);

    /** v7.0 清空 L2 滚动摘要与水位线 */
    TutorSessionVO clearSummary(Long userId, Long sessionId);

    void deleteSession(Long userId, Long sessionId);
}
