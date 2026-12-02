package com.card.learn.module.community.controller;

import lombok.RequiredArgsConstructor;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.Result;
import com.card.learn.module.community.service.IBizCommentLikeService;
import com.card.learn.infrastructure.security.SecurityUtils;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序点赞Controller
 * 用户身份从 SecurityContext 取，禁止信任前端传入的 userId（防 IDOR）。
 */
@RestController
@RequestMapping("/miniprogram/like")
@Api(tags = "小程序点赞")
@RequiredArgsConstructor
public class MiniLikeController {

    private final IBizCommentLikeService likeService;

    private final SecurityUtils securityUtils;

    /**
     * 切换评论点赞/踩状态
     * @param likeType 1=喜欢, 2=不喜欢
     * @return 0=取消, 1=喜欢, 2=不喜欢
     */
    @PostMapping("/comment/{commentId}")
    @ApiOperation("切换评论点赞状态")
    public Result<Integer> likeComment(@PathVariable Long commentId,
                                       @RequestParam(required = false) Long userId,
                                       @RequestParam Integer likeType) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        int result = likeService.toggleCommentLike(commentId, currentUserId, likeType);
        return Result.success(result);
    }

    /**
     * 切换回复点赞/踩状态
     * @param likeType 1=喜欢, 2=不喜欢
     * @return 0=取消, 1=喜欢, 2=不喜欢
     */
    @PostMapping("/reply/{replyId}")
    @ApiOperation("切换回复点赞状态")
    public Result<Integer> likeReply(@PathVariable Long replyId,
                                     @RequestParam(required = false) Long userId,
                                     @RequestParam Integer likeType) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        int result = likeService.toggleReplyLike(replyId, currentUserId, likeType);
        return Result.success(result);
    }
}
