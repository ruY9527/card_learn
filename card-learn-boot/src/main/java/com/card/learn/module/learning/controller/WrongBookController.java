package com.card.learn.module.learning.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.WrongBookBatchDismissDTO;
import com.card.learn.module.learning.model.vo.WrongBookExportVO;
import com.card.learn.module.learning.model.vo.WrongBookSummaryVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.model.vo.WrongWeeklyDigestVO;
import com.card.learn.module.learning.service.IWrongBookService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 自动错题本控制器
 */
@RestController
@RequestMapping("/learning/wrong-book")
@Api(tags = "自动错题本")
@RequiredArgsConstructor
public class WrongBookController {

    private final IWrongBookService wrongBookService;

    private final SecurityUtils securityUtils;

    @GetMapping("/summary")
    @ApiOperation("错题本概览")
    public Result<WrongBookSummaryVO> summary() {
        return Result.success(wrongBookService.summary(securityUtils.getCurrentUserId()));
    }

    @GetMapping("/list")
    @ApiOperation("分页查询错题")
    public Result<Page<WrongCardVO>> list(@RequestParam(required = false) Long subjectId,
                                          @RequestParam(required = false) Long chapterId,
                                          @RequestParam(required = false) String sortBy,
                                          @RequestParam(defaultValue = "1") Integer pageNum,
                                          @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(wrongBookService.list(securityUtils.getCurrentUserId(), subjectId,
                chapterId, sortBy, pageNum, pageSize));
    }

    @PostMapping("/dismiss/{cardId}")
    @ApiOperation("手动移出错题本")
    public Result<Void> dismiss(@PathVariable Long cardId) {
        wrongBookService.dismiss(securityUtils.getCurrentUserId(), cardId);
        return Result.success();
    }

    @GetMapping("/weekly-digest")
    @ApiOperation("近 7 天个人错题复盘周报（v3.2）")
    public Result<WrongWeeklyDigestVO> weeklyDigest() {
        return Result.success(wrongBookService.weeklyDigest(securityUtils.getCurrentUserId()));
    }

    @PostMapping("/batch-dismiss")
    @ApiOperation("批量移出错题本（v3.8，单次上限 100、幂等去重）")
    public Result<Integer> batchDismiss(@RequestBody(required = false) WrongBookBatchDismissDTO dto) {
        return Result.success(wrongBookService.batchDismiss(securityUtils.getCurrentUserId(),
                dto == null ? null : dto.getCardIds()));
    }

    @GetMapping("/export")
    @ApiOperation("导出当前用户错题本为 Markdown 复盘清单（v3.8）")
    public Result<WrongBookExportVO> export(@RequestParam(required = false) Long subjectId) {
        return Result.success(wrongBookService.exportMarkdown(securityUtils.getCurrentUserId(), subjectId));
    }
}
