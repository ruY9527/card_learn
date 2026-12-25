package com.card.learn.module.ai.tutor.support;

import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionCreateDTO;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorSession;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 私教会话模式规范化、RAG 引用序列化与 VO 映射纯辅助类（v4.4 从 AiTutorServiceImpl 解压）
 */
public final class TutorFormatSupport {

    private static final String MODE_SOCRATIC = "SOCRATIC";
    private static final String MODE_QA = "QA";
    private static final String MODE_EXAMPLE = "EXAMPLE";
    private static final int TITLE_MAX = 128;

    private TutorFormatSupport() {
    }

    public static String normalizeMode(String mode) {
        if (MODE_QA.equalsIgnoreCase(mode)) {
            return MODE_QA;
        }
        if (MODE_EXAMPLE.equalsIgnoreCase(mode)) {
            return MODE_EXAMPLE;
        }
        return MODE_SOCRATIC;
    }

    public static String resolveTitle(TutorSessionCreateDTO dto) {
        if (dto.getTitle() != null && !dto.getTitle().trim().isEmpty()) {
            String trimmed = dto.getTitle().trim();
            return trimmed.length() > TITLE_MAX ? trimmed.substring(0, TITLE_MAX) : trimmed;
        }
        if (dto.getCardId() != null) {
            return "卡片 #" + dto.getCardId() + " 苏格拉底私教";
        }
        return "苏格拉底私教对话";
    }

    public static String serializeSources(ObjectMapper objectMapper, List<AiCompanionVO.RagSourceVO> sources) {
        if (sources == null || sources.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static List<AiCompanionVO.RagSourceVO> parseSources(ObjectMapper objectMapper, String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<AiCompanionVO.RagSourceVO>();
        }
        try {
            List<AiCompanionVO.RagSourceVO> parsed = objectMapper.readValue(json,
                    new TypeReference<List<AiCompanionVO.RagSourceVO>>() {});
            return parsed == null ? new ArrayList<AiCompanionVO.RagSourceVO>() : parsed;
        } catch (Exception ignored) {
            return new ArrayList<AiCompanionVO.RagSourceVO>();
        }
    }

    public static TutorSessionVO toSessionVO(BizAiTutorSession session) {
        TutorSessionVO vo = new TutorSessionVO();
        vo.setSessionId(session.getSessionId());
        vo.setCardId(session.getCardId());
        vo.setSubjectId(session.getSubjectId());
        vo.setTitle(session.getTitle());
        vo.setMode(session.getMode());
        vo.setMessageCount(session.getMessageCount() == null ? 0 : session.getMessageCount());
        vo.setLastActiveAt(session.getLastActiveAt());
        vo.setCreateTime(session.getCreateTime());
        return vo;
    }

    public static TutorMessageVO toMessageVO(ObjectMapper objectMapper, BizAiTutorMessage message) {
        TutorMessageVO vo = new TutorMessageVO();
        vo.setMessageId(message.getMessageId());
        vo.setSessionId(message.getSessionId());
        vo.setRole(message.getRole());
        vo.setContent(message.getContent());
        vo.setRagSources(parseSources(objectMapper, message.getRagSourcesJson()));
        vo.setModelName(message.getModelName());
        vo.setTokenUsed(message.getTokenUsed() == null ? 0 : message.getTokenUsed());
        vo.setCreateTime(message.getCreateTime());
        return vo;
    }
}
