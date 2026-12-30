package com.card.learn.module.ai.tutor.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.tutor.model.dto.TutorMessageSendDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionCreateDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionSettingsDTO;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorReplyVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import com.card.learn.module.ai.tutor.service.IAiTutorService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI 多轮苏格拉底私教控制器（v3.0 + v7.0 模型切换、L2 摘要与 SSE 流式）
 */
@RestController
@RequestMapping("/ai/tutor")
@Api(tags = "AI 多轮私教")
@RequiredArgsConstructor
public class AiTutorController {

    private final IAiTutorService aiTutorService;
    private final SecurityUtils securityUtils;

    @GetMapping("/sessions")
    @ApiOperation("查询我的私教会话列表")
    public Result<List<TutorSessionVO>> listSessions() {
        return Result.success(aiTutorService.listSessions(securityUtils.getCurrentUserId()));
    }

    @PostMapping("/sessions")
    @ApiOperation("创建私教会话（可绑定 cardId 与模型 profileId）")
    public Result<TutorSessionVO> createSession(@RequestBody(required = false) TutorSessionCreateDTO dto) {
        return Result.success(aiTutorService.createSession(securityUtils.getCurrentUserId(), dto));
    }

    @PutMapping("/sessions/{sessionId}/settings")
    @ApiOperation("会话中途无损切换模型 / 模式 / 重命名")
    public Result<TutorSessionVO> updateSettings(@PathVariable Long sessionId,
                                                 @RequestBody(required = false) TutorSessionSettingsDTO dto) {
        return Result.success(aiTutorService.updateSessionSettings(securityUtils.getCurrentUserId(), sessionId, dto));
    }

    @PostMapping("/sessions/{sessionId}/summarize")
    @ApiOperation("手动触发 L2 滚动上下文摘要压缩")
    public Result<TutorSessionVO> summarizeSession(@PathVariable Long sessionId) {
        return Result.success(aiTutorService.summarizeSession(securityUtils.getCurrentUserId(), sessionId));
    }

    @DeleteMapping("/sessions/{sessionId}/summary")
    @ApiOperation("清空会话 L2 滚动摘要记忆")
    public Result<TutorSessionVO> clearSummary(@PathVariable Long sessionId) {
        return Result.success(aiTutorService.clearSummary(securityUtils.getCurrentUserId(), sessionId));
    }

    @GetMapping("/sessions/{sessionId}/messages")
    @ApiOperation("查询会话消息历史（仅会话所属用户）")
    public Result<List<TutorMessageVO>> listMessages(@PathVariable Long sessionId) {
        return Result.success(aiTutorService.listMessages(securityUtils.getCurrentUserId(), sessionId));
    }

    @PostMapping("/sessions/{sessionId}/messages")
    @ApiOperation("发送追问并返回 AI 回复与 RAG 引用来源")
    public Result<TutorReplyVO> sendMessage(@PathVariable Long sessionId,
                                            @RequestBody(required = false) TutorMessageSendDTO dto) {
        return Result.success(aiTutorService.sendMessage(securityUtils.getCurrentUserId(), sessionId, dto));
    }

    @PostMapping(value = "/sessions/{sessionId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @ApiOperation("v7.0 SSE 流式追问（实时返回 delta 事件与最终 done 事件）")
    public SseEmitter streamMessage(@PathVariable Long sessionId,
                                    @RequestBody(required = false) TutorMessageSendDTO dto) {
        return aiTutorService.streamMessage(securityUtils.getCurrentUserId(), sessionId, dto);
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ApiOperation("删除个人会话及明细（严格校验归属）")
    public Result<Void> deleteSession(@PathVariable Long sessionId) {
        aiTutorService.deleteSession(securityUtils.getCurrentUserId(), sessionId);
        return Result.success();
    }
}
