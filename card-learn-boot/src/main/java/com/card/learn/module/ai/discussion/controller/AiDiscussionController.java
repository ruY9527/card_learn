package com.card.learn.module.ai.discussion.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.discussion.model.dto.ArenaCompareDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionCreateDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionInterjectDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionToCardsDTO;
import com.card.learn.module.ai.discussion.model.vo.ArenaCompareVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionDetailVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionSessionVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionToCardsVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionTurnResultVO;
import com.card.learn.module.ai.discussion.service.IAiDiscussionService;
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
 * v7.0 多 AI 自主协同圆桌对话 & 双模型同题竞技场控制器
 */
@RestController
@RequestMapping("/ai/discussion")
@Api(tags = "多 AI 自主协同对话与竞技场")
@RequiredArgsConstructor
public class AiDiscussionController {

    private final IAiDiscussionService discussionService;
    private final SecurityUtils securityUtils;

    @GetMapping("/sessions")
    @ApiOperation("查询我的多 AI 圆桌会话列表")
    public Result<List<DiscussionSessionVO>> listSessions() {
        return Result.success(discussionService.listSessions(securityUtils.getCurrentUserId()));
    }

    @PostMapping("/sessions")
    @ApiOperation("创建多 AI 自主协同圆桌会话")
    public Result<DiscussionDetailVO> createSession(@RequestBody DiscussionCreateDTO dto) {
        return Result.success(discussionService.createSession(securityUtils.getCurrentUserId(), dto));
    }

    @GetMapping("/sessions/{discussionId}")
    @ApiOperation("查询多 AI 圆桌详情与历史发言")
    public Result<DiscussionDetailVO> getDetail(@PathVariable Long discussionId) {
        return Result.success(discussionService.getSessionDetail(securityUtils.getCurrentUserId(), discussionId));
    }

    @PostMapping("/sessions/{discussionId}/next-turn")
    @ApiOperation("推进下一位 AI 自主发言（带轮次与 Token 熔断保护）")
    public Result<DiscussionTurnResultVO> nextTurn(@PathVariable Long discussionId) {
        return Result.success(discussionService.nextTurn(securityUtils.getCurrentUserId(), discussionId));
    }

    @PostMapping("/sessions/{discussionId}/interject")
    @ApiOperation("学习者暂停并插话引导多 AI 讨论")
    public Result<DiscussionDetailVO> interject(@PathVariable Long discussionId,
                                                @RequestBody DiscussionInterjectDTO dto) {
        return Result.success(discussionService.interject(securityUtils.getCurrentUserId(), discussionId, dto));
    }

    @PostMapping("/sessions/{discussionId}/summarize")
    @ApiOperation("生成多 AI 圆桌精讲总结")
    public Result<DiscussionSessionVO> summarize(@PathVariable Long discussionId) {
        return Result.success(discussionService.summarize(securityUtils.getCurrentUserId(), discussionId));
    }

    @PostMapping("/sessions/{discussionId}/to-cards")
    @ApiOperation("将多 AI 圆桌讨论一键提炼为复习闪卡（可选落入草稿箱）")
    public Result<DiscussionToCardsVO> toCards(@PathVariable Long discussionId,
                                               @RequestBody(required = false) DiscussionToCardsDTO dto) {
        return Result.success(discussionService.extractCards(securityUtils.getCurrentUserId(), discussionId, dto));
    }

    @DeleteMapping("/sessions/{discussionId}")
    @ApiOperation("删除个人多 AI 圆桌会话")
    public Result<Void> deleteSession(@PathVariable Long discussionId) {
        discussionService.deleteSession(securityUtils.getCurrentUserId(), discussionId);
        return Result.success();
    }

    @PostMapping("/arena")
    @ApiOperation("双模型同题竞技场（并行对比两款模型解答与耗时）")
    public Result<ArenaCompareVO> compareArena(@RequestBody ArenaCompareDTO dto) {
        return Result.success(discussionService.compareArena(securityUtils.getCurrentUserId(), dto));
    }
}
