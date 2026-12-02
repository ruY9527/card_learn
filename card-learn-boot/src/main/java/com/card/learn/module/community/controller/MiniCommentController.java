package com.card.learn.module.community.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.module.community.model.dto.CommentQueryDTO;
import com.card.learn.module.community.model.dto.CommentSubmitDTO;
import com.card.learn.module.community.model.dto.NoteQueryDTO;
import com.card.learn.module.community.model.entity.BizCardComment;
import com.card.learn.module.community.model.vo.CommentStats;
import com.card.learn.module.community.service.IBizCardCommentService;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.community.model.vo.CommentVO;
import com.card.learn.module.community.model.vo.NoteVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.card.learn.common.constant.CommentStatus;

/**
 * 小程序评论/笔记Controller
 * 所有用户私有读写均以 SecurityContext 取当前登录用户，禁止信任前端传入的 userId（防 IDOR）。
 */
@RestController
@RequestMapping("/miniprogram")
@Api(tags = "小程序评论/笔记")
@RequiredArgsConstructor
public class MiniCommentController {

    private final IBizCardCommentService commentService;
    private final SecurityUtils securityUtils;

    /**
     * 提交评论（可同时标记为笔记）
     */
    @PostMapping("/comment/submit")
    @ApiOperation("提交评论")
    public Result<Long> submit(@RequestBody @Validated CommentSubmitDTO dto) {
        Long currentUserId = requireLogin(AppMessages.PLEASE_LOGIN_SUBMIT_COMMENT);
        // 仅从 DTO 拷贝客户端可写字段，userId/status/点赞数等由服务端决定，防 Mass Assignment
        BizCardComment comment = new BizCardComment();
        comment.setCardId(dto.getCardId());
        comment.setContent(dto.getContent());
        comment.setRating(dto.getRating());
        comment.setCommentType(dto.getCommentType());
        comment.setIsNote(dto.getIsNote());
        comment.setUserId(currentUserId);
        BizCardComment saved = commentService.submitComment(comment);
        return Result.success(saved.getCommentId());
    }

    /**
     * 获取卡片评论列表（游客可读，userId 仅用于标记当前用户是否已点赞）
     */
    @GetMapping("/comment/list/{cardId}")
    @ApiOperation("获取卡片评论列表")
    public Result<Page<CommentVO>> list(@PathVariable Long cardId, CommentQueryDTO queryDTO,
                                        @RequestParam(required = false) Long userId) {
        queryDTO.setCardId(cardId);
        queryDTO.setStatus(CommentStatus.PENDING.getCode());
        return Result.success(commentService.pageComments(queryDTO, userId));
    }

    /**
     * 获取卡片评论统计
     */
    @GetMapping("/comment/stats/{cardId}")
    @ApiOperation("获取卡片评论统计")
    public Result<CommentStats> stats(@PathVariable Long cardId) {
        return Result.success(commentService.getCommentStats(cardId));
    }

    /**
     * 获取我的笔记列表
     */
    @GetMapping("/note/my")
    @ApiOperation("获取我的笔记列表")
    public Result<Page<NoteVO>> myNotes(NoteQueryDTO queryDTO) {
        queryDTO.setUserId(requireLogin(AppMessages.PLEASE_LOGIN_FIRST));
        return Result.success(commentService.pageMyNotes(queryDTO));
    }

    /**
     * 编辑笔记
     */
    @PutMapping("/note/{noteId}")
    @ApiOperation("编辑笔记")
    public Result<Void> editNote(@PathVariable Long noteId,
                                 @RequestParam(required = false) Long userId,
                                 @RequestBody String content) {
        commentService.editNote(noteId, requireLogin(AppMessages.PLEASE_LOGIN_FIRST), content);
        return Result.success();
    }

    /**
     * 删除笔记
     */
    @DeleteMapping("/note/{noteId}")
    @ApiOperation("删除笔记")
    public Result<Void> deleteNote(@PathVariable Long noteId,
                                   @RequestParam(required = false) Long userId) {
        commentService.deleteNote(noteId, requireLogin(AppMessages.PLEASE_LOGIN_FIRST));
        return Result.success();
    }

    /**
     * 导出笔记
     */
    @GetMapping("/note/export")
    @ApiOperation("导出笔记")
    public Result<String> exportNotes(NoteQueryDTO queryDTO) {
        queryDTO.setUserId(requireLogin(AppMessages.PLEASE_LOGIN_FIRST));
        return Result.success(commentService.exportMyNotes(queryDTO));
    }

    /**
     * 取当前登录用户ID，未登录时抛出对应提示
     */
    private Long requireLogin(String message) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            throw new BusinessException(message);
        }
        return currentUserId;
    }
}
