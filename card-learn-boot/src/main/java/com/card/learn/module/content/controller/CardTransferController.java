package com.card.learn.module.content.controller;

import com.card.learn.common.model.PageResultVO;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.model.dto.ImportCommitDTO;
import com.card.learn.module.content.model.dto.ObsidianSyncDTO;
import com.card.learn.module.content.model.vo.ImportPreviewVO;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.ObsidianSyncVO;
import com.card.learn.module.content.model.vo.TransferLogVO;
import com.card.learn.module.content.service.ICardTransferService;
import com.card.learn.module.content.transfer.CardFileExporter;
import com.card.learn.module.content.transfer.ObsidianSyncSupport;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

/**
 * 多格式批量导入导出控制器（v1.7，管理员权限）
 */
@RestController
@RequestMapping("/content/transfer")
@Api(tags = "卡片导入导出中心")
@RequiredArgsConstructor
public class CardTransferController {

    private final ICardTransferService transferService;
    private final ObsidianSyncSupport obsidianSyncSupport;
    private final SecurityUtils securityUtils;

    @PostMapping("/import/preview")
    @ApiOperation("上传文件执行 Dry-Run 导入预演")
    public Result<ImportPreviewVO> previewImport(
            @RequestParam("file") MultipartFile file,
            @RequestParam("subjectId") Long subjectId,
            @RequestParam(value = "format", defaultValue = "AUTO") String format) {
        return Result.success(transferService.previewImport(file, subjectId, format, securityUtils.getCurrentUserId()));
    }

    @PostMapping("/import/commit")
    @ApiOperation("确认提交批量导入")
    public Result<ImportSummaryVO> commitImport(@RequestBody ImportCommitDTO dto) {
        return Result.success(transferService.commitImport(dto, securityUtils.getCurrentUserId()));
    }

    @GetMapping("/export")
    @ApiOperation("按科目/章节/标签批量导出卡片")
    public ResponseEntity<byte[]> exportCards(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "chapterId", required = false) Long chapterId,
            @RequestParam(value = "tagId", required = false) Long tagId,
            @RequestParam(value = "format", defaultValue = "JSON") String format) {
        CardFileExporter.ExportPayload payload = transferService.exportAdminCards(
                subjectId, chapterId, tagId, format, securityUtils.getCurrentUserId());
        return buildDownloadResponse(payload);
    }

    @GetMapping("/logs")
    @ApiOperation("分页查询导入导出审计记录")
    public Result<PageResultVO<TransferLogVO>> pageLogs(
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(value = "direction", required = false) String direction) {
        return Result.success(transferService.pageTransferLogs(pageNum, pageSize, direction));
    }

    @GetMapping("/obsidian/export")
    @ApiOperation("导出带 YAML Frontmatter 的 Obsidian Markdown 讲义")
    public Result<String> exportObsidian(@RequestParam(value = "subjectId", required = false) Long subjectId) {
        return Result.success(obsidianSyncSupport.exportMarkdown(subjectId, securityUtils.getCurrentUserId()));
    }

    @PostMapping("/obsidian/sync")
    @ApiOperation("Obsidian Frontmatter 增量预演或应用变更")
    public Result<ObsidianSyncVO> syncObsidian(@RequestBody ObsidianSyncDTO dto) {
        Long userId = securityUtils.getCurrentUserId();
        return Result.success(obsidianSyncSupport.sync(dto, userId, securityUtils.isAdmin()));
    }

    public static ResponseEntity<byte[]> buildDownloadResponse(CardFileExporter.ExportPayload payload) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(payload.getContentType()));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(payload.getFileName(), StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(payload.getBytes());
    }
}
