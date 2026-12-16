package com.card.learn.module.content.controller;

import com.card.learn.common.model.PageResultVO;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.model.dto.PipelineCommitDTO;
import com.card.learn.module.content.model.dto.PipelineJobQueryDTO;
import com.card.learn.module.content.model.dto.PipelineRetryDTO;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.PipelineJobDetailVO;
import com.card.learn.module.content.model.vo.PipelineJobVO;
import com.card.learn.module.content.service.IBizPipelineJobService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 教材抽卡异步流水线控制器（v1.7，管理员权限）
 */
@RestController
@RequestMapping("/content/pipeline")
@Api(tags = "教材抽卡流水线")
@RequiredArgsConstructor
public class PipelineJobController {

    private final IBizPipelineJobService pipelineJobService;
    private final SecurityUtils securityUtils;

    @PostMapping("/jobs")
    @ApiOperation("上传教材并启动异步抽卡任务")
    public Result<PipelineJobVO> createJob(@RequestParam("file") MultipartFile file,
                                           @RequestParam("subjectId") Long subjectId,
                                           @RequestParam(value = "parserMode", defaultValue = "auto") String parserMode,
                                           @RequestParam(value = "enableJudge", defaultValue = "false") Boolean enableJudge,
                                           @RequestParam(value = "bookSlug", required = false) String bookSlug) {
        Long userId = securityUtils.getCurrentUserId();
        return Result.success(pipelineJobService.createAndStartJob(
                file, subjectId, parserMode, enableJudge, bookSlug, userId));
    }

    @GetMapping("/jobs")
    @ApiOperation("分页查询流水线任务")
    public Result<PageResultVO<PipelineJobVO>> pageJobs(PipelineJobQueryDTO queryDTO) {
        return Result.success(pipelineJobService.pageJobs(queryDTO));
    }

    @GetMapping("/jobs/{jobId}")
    @ApiOperation("获取流水线任务详情与阶段日志")
    public Result<PipelineJobDetailVO> getJobDetail(@PathVariable Long jobId) {
        return Result.success(pipelineJobService.getJobDetail(jobId));
    }

    @PostMapping("/jobs/{jobId}/retry")
    @ApiOperation("断点续跑失败或已取消的任务")
    public Result<Void> retryJob(@PathVariable Long jobId,
                                 @RequestBody(required = false) PipelineRetryDTO retryDTO) {
        pipelineJobService.retryJob(jobId, retryDTO);
        return Result.success();
    }

    @PostMapping("/jobs/{jobId}/cancel")
    @ApiOperation("取消运行中或排队中的任务")
    public Result<Void> cancelJob(@PathVariable Long jobId) {
        pipelineJobService.cancelJob(jobId);
        return Result.success();
    }

    @DeleteMapping("/jobs/{jobId}")
    @ApiOperation("删除已结束的任务")
    public Result<Void> deleteJob(@PathVariable Long jobId,
                                  @RequestParam(value = "cleanFiles", defaultValue = "false") boolean cleanFiles) {
        pipelineJobService.deleteJob(jobId, cleanFiles);
        return Result.success();
    }

    @GetMapping("/jobs/{jobId}/cards")
    @ApiOperation("分页审阅指定分档候选卡片")
    public Result<PageResultVO<ImportCardItem>> listGradeCards(
            @PathVariable Long jobId,
            @RequestParam(value = "grade", defaultValue = "passed") String grade,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return Result.success(pipelineJobService.listGradeCards(jobId, grade, pageNum, pageSize));
    }

    @PostMapping("/jobs/{jobId}/commit")
    @ApiOperation("提交候选卡片入库或进入审批流")
    public Result<ImportSummaryVO> commitGradeCards(@PathVariable Long jobId,
                                                    @RequestBody PipelineCommitDTO commitDTO) {
        Long userId = securityUtils.getCurrentUserId();
        return Result.success(pipelineJobService.commitGradeCards(jobId, commitDTO, userId));
    }
}
