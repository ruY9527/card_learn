package com.card.learn.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.AppMessages;
import com.card.learn.common.Result;
import com.card.learn.dto.CommentQueryDTO;
import com.card.learn.dto.CommentSubmitDTO;
import com.card.learn.dto.NoteQueryDTO;
import com.card.learn.entity.BizCardComment;
import com.card.learn.mapper.CommentStats;
import com.card.learn.util.SecurityUtils;
import com.card.learn.service.IBizCardCommentService;
import com.card.learn.vo.CommentVO;
import com.card.learn.vo.NoteVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序评论/笔记Controller
 * 所有用户私有读写均从 SecurityContext 取当前登录用户，禁止信任前端传入的 userId（防 IDOR）。
 */
@RestController
@RequestMapping("/miniprogram")
@Api(tags = "小程序评论/笔记")
public class MiniCommentController {

    @Autowired
    private IBizCardCommentService commentService;

    @Autowired
    private SecurityUtils securityUtils;

    /**
     * 提交评论（可同时标记为笔记）
     */
    @PostMapping("/comment/submit")
    @ApiOperation("提交评论")
    public Result<Long> submit(@RequestBody @Validated CommentSubmitDTO dto) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_SUBMIT_COMMENT);
        }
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
        queryDTO.setStatus("0");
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
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        queryDTO.setUserId(currentUserId);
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
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        commentService.editNote(noteId, currentUserId, content);
        return Result.success();
    }

    /**
     * 删除笔记
     */
    @DeleteMapping("/note/{noteId}")
    @ApiOperation("删除笔记")
    public Result<Void> deleteNote(@PathVariable Long noteId,
                                   @RequestParam(required = false) Long userId) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        commentService.deleteNote(noteId, currentUserId);
        return Result.success();
    }

    /**
     * 导出笔记
     */
    @GetMapping("/note/export")
    @ApiOperation("导出笔记")
    public Result<String> exportNotes(NoteQueryDTO queryDTO) {
        Long currentUserId = securityUtils.getCurrentUserId();
        if (currentUserId == null) {
            return Result.error(AppMessages.PLEASE_LOGIN_FIRST);
        }
        queryDTO.setUserId(currentUserId);
        queryDTO.setPageSize(1000);
        Page<NoteVO> page = commentService.pageMyNotes(queryDTO);
        StringBuilder sb = new StringBuilder();
        for (NoteVO note : page.getRecords()) {
            sb.append("## ").append(note.getCardFrontContent()).append("\n\n");
            sb.append(note.getContent()).append("\n\n");
            sb.append("---\n\n");
        }
        return Result.success(sb.toString());
    }
}
