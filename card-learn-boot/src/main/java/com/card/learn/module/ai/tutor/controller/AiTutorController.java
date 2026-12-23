package com.card.learn.module.ai.tutor.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.tutor.model.dto.TutorMessageSendDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionCreateDTO;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorReplyVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import com.card.learn.module.ai.tutor.service.IAiTutorService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 多轮苏格拉底私教控制器（v3.0，登录态鉴权，身份取自 SecurityUtils）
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
    @ApiOperation("创建私教会话（可绑定 cardId）")
    public Result<TutorSessionVO> createSession(@RequestBody(required = false) TutorSessionCreateDTO dto) {
        return Result.success(aiTutorService.createSession(securityUtils.getCurrentUserId(), dto));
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

    @DeleteMapping("/sessions/{sessionId}")
    @ApiOperation("删除个人会话及明细（严格校验归属）")
    public Result<Void> deleteSession(@PathVariable Long sessionId) {
        aiTutorService.deleteSession(securityUtils.getCurrentUserId(), sessionId);
        return Result.success();
    }
}
