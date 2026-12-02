package com.card.learn.module.community.controller;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.Result;
import com.card.learn.module.community.model.entity.BizCardReply;
import com.card.learn.module.community.service.IBizCardReplyService;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.community.model.vo.ReplyVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 小程序回复Controller
 * 用户身份从 SecurityContext 取，禁止信任前端传入的 userId（防 IDOR）。
 */
@RestController
@RequestMapping("/miniprogram/reply")
@Api(tags = "小程序回复")
@RequiredArgsConstructor
public class MiniReplyController {

    private final IBizCardReplyService replyService;

    private final SecurityUtils securityUtils;

    /**
     * 提交回复
     */
    @PostMapping("/{commentId}")
    @ApiOperation("提交回复")
    public Result<Long> submit(@PathVariable Long commentId, @RequestBody @Validated BizCardReply reply) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_REPLY);
        }
        reply.setUserId(currentUserId);
        reply.setCommentId(commentId);
        BizCardReply saved = replyService.submitReply(reply);
        return Result.success(saved.getReplyId());
    }

    /**
     * 获取评论的回复列表（懒加载）
     */
    @GetMapping("/list/{commentId}")
    @ApiOperation("获取回复列表")
    public Result<Page<ReplyVO>> list(@PathVariable Long commentId,
                                      @RequestParam(required = false) Long userId,
                                      @RequestParam(defaultValue = "1") Integer pageNum,
                                      @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(replyService.pageReplies(commentId, userId, pageNum, pageSize));
    }

    /**
     * 获取子回复列表
     */
    @GetMapping("/children/{parentReplyId}")
    @ApiOperation("获取子回复列表")
    public Result<List<ReplyVO>> children(@PathVariable Long parentReplyId,
                                          @RequestParam(required = false) Long userId) {
        return Result.success(replyService.getChildrenReplies(parentReplyId, userId));
    }

    /**
     * 删除回复
     */
    @DeleteMapping("/{replyId}")
    @ApiOperation("删除回复")
    public Result<Void> delete(@PathVariable Long replyId,
                               @RequestParam(required = false) Long userId) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        replyService.deleteReply(replyId, currentUserId);
        return Result.success();
    }
}
