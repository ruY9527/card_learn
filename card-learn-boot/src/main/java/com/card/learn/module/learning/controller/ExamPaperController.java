package com.card.learn.module.learning.controller;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.ExamPaperImportCommitDTO;
import com.card.learn.module.learning.model.dto.ExamPaperImportDTO;
import com.card.learn.module.learning.model.dto.ExamPaperSaveDTO;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamPaperExportVO;
import com.card.learn.module.learning.model.vo.ExamPaperImportCommitVO;
import com.card.learn.module.learning.model.vo.ExamPaperImportPreviewVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.service.IExamPaperImportService;
import com.card.learn.module.learning.service.IExamPaperService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 真题与模拟试卷管理控制器（v2.0，管理端）
 */
@RestController
@RequestMapping("/content/exam")
@Api(tags = "真题试卷管理")
@RequiredArgsConstructor
public class ExamPaperController {

    private final IExamPaperService examPaperService;
    private final IExamPaperImportService examPaperImportService;
    private final SecurityUtils securityUtils;

    @GetMapping("/papers")
    @ApiOperation("查询真题与模拟试卷列表")
    public Result<List<ExamPaperVO>> listPapers(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "status", required = false) String status) {
        return Result.success(examPaperService.listPapers(subjectId, status));
    }

    @PostMapping("/papers")
    @ApiOperation("创建真题或模拟试卷")
    public Result<ExamPaperVO> createPaper(@RequestBody ExamPaperSaveDTO dto) {
        return Result.success(examPaperService.createPaper(securityUtils.getCurrentUserId(), dto));
    }

    @PutMapping("/papers/{paperId}")
    @ApiOperation("更新试卷信息或发布状态")
    public Result<ExamPaperVO> updatePaper(
            @PathVariable Long paperId,
            @RequestBody ExamPaperSaveDTO dto) {
        return Result.success(examPaperService.updatePaper(paperId, dto));
    }

    @DeleteMapping("/papers/{paperId}")
    @ApiOperation("归档试卷")
    public Result<Void> archivePaper(@PathVariable Long paperId) {
        examPaperService.archivePaper(paperId);
        return Result.success();
    }

    @PostMapping("/papers/{paperId}/questions")
    @ApiOperation("批量新增试卷题目")
    public Result<Integer> addQuestions(
            @PathVariable Long paperId,
            @RequestBody List<ExamQuestionSaveDTO> questions) {
        return Result.success(examPaperService.addQuestions(paperId, questions));
    }

    @GetMapping("/papers/{paperId}/questions")
    @ApiOperation("查询试卷下全部题目（管理端维护）")
    public Result<List<BizExamQuestion>> listQuestions(@PathVariable Long paperId) {
        requireAdmin();
        return Result.success(examPaperService.listQuestions(paperId));
    }

    @PutMapping("/questions/{questionId}")
    @ApiOperation("更新单道试卷题目并重算总分")
    public Result<BizExamQuestion> updateQuestion(
            @PathVariable Long questionId,
            @RequestBody ExamQuestionSaveDTO dto) {
        requireAdmin();
        return Result.success(examPaperService.updateQuestion(questionId, dto));
    }

    @DeleteMapping("/questions/{questionId}")
    @ApiOperation("删除单道试卷题目并重算题数与总分")
    public Result<Void> deleteQuestion(@PathVariable Long questionId) {
        requireAdmin();
        examPaperService.deleteQuestion(questionId);
        return Result.success();
    }

    @PostMapping("/import/preview")
    @ApiOperation("Dry-Run 预演导入 JSON/Markdown 试卷包")
    public Result<ExamPaperImportPreviewVO> previewImport(@RequestBody ExamPaperImportDTO dto) {
        requireAdmin();
        return Result.success(examPaperImportService.preview(dto, securityUtils.getCurrentUserId()));
    }

    @PostMapping("/import/commit")
    @ApiOperation("确认落库预演试卷")
    public Result<ExamPaperImportCommitVO> commitImport(@RequestBody ExamPaperImportCommitDTO dto) {
        requireAdmin();
        return Result.success(examPaperImportService.commit(dto, securityUtils.getCurrentUserId()));
    }

    @GetMapping("/papers/{paperId}/export")
    @ApiOperation("导出指定试卷为 JSON 或 Markdown")
    public Result<ExamPaperExportVO> exportPaper(
            @PathVariable Long paperId,
            @RequestParam(value = "format", defaultValue = "json") String format) {
        requireAdmin();
        return Result.success(examPaperImportService.export(paperId, format));
    }

    private void requireAdmin() {
        if (!securityUtils.isAdmin()) {
            throw new BusinessException("仅管理员可执行试卷导入导出");
        }
    }
}
