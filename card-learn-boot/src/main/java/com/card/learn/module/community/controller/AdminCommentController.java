package com.card.learn.module.community.controller;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.community.model.dto.CommentQueryDTO;
import com.card.learn.module.community.model.dto.NoteQueryDTO;
import com.card.learn.module.community.service.IBizCardCommentService;
import com.card.learn.module.community.model.vo.CommentVO;
import com.card.learn.module.community.model.vo.NoteVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.*;

/**
 * 评论管理Controller（管理员）
 */
@RestController
@RequestMapping("/admin/comment")
@Api(tags = "评论管理")
@RequiredArgsConstructor
public class AdminCommentController {

    private final IBizCardCommentService commentService;

    /**
     * 分页查询评论列表
     */
    @GetMapping("/page")
    @ApiOperation("分页查询评论列表")
    public Result<Page<CommentVO>> page(CommentQueryDTO queryDTO) {
        return Result.success(commentService.pageComments(queryDTO, null));
    }

    /**
     * 管理员回复评论
     */
    @PostMapping("/reply/{commentId}")
    @ApiOperation("管理员回复评论")
    public Result<Void> reply(@PathVariable Long commentId, @RequestBody String reply) {
        commentService.adminReply(commentId, reply);
        return Result.success();
    }

    /**
     * 处理评论
     */
    @PostMapping("/handle/{commentId}")
    @ApiOperation("处理评论")
    public Result<Void> handle(@PathVariable Long commentId, @RequestParam String status) {
        commentService.handleComment(commentId, status);
        return Result.success();
    }

    /**
     * 删除评论
     */
    @DeleteMapping("/{commentId}")
    @ApiOperation("删除评论")
    public Result<Void> delete(@PathVariable Long commentId) {
        commentService.removeById(commentId);
        return Result.success();
    }

    /**
     * 分页查询所有笔记（管理员）
     */
    @GetMapping("/notes")
    @ApiOperation("查询所有笔记")
    public Result<Page<NoteVO>> allNotes(NoteQueryDTO queryDTO) {
        return Result.success(commentService.pageMyNotes(queryDTO));
    }

    /**
     * 管理员导出笔记（按筛选条件导出全部笔记，不强制绑定当前用户）
     */
    @GetMapping("/note/export")
    @ApiOperation("管理员导出笔记")
    public Result<String> exportNotes(NoteQueryDTO queryDTO) {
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
