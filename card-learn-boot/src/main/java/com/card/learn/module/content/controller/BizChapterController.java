package com.card.learn.module.content.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.model.dto.ChapterAssignDTO;
import com.card.learn.module.content.model.dto.ChapterAutoMatchDTO;
import com.card.learn.module.content.model.dto.ChapterDTO;
import com.card.learn.module.content.model.vo.ChapterAutoMatchVO;
import com.card.learn.module.content.model.vo.ChapterTreeVO;
import com.card.learn.module.content.service.IBizChapterService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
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

import java.util.List;

/**
 * 章节目录树控制器
 */
@RestController
@RequestMapping("/chapter")
@Api(tags = "章节目录树")
@RequiredArgsConstructor
public class BizChapterController {

    private final IBizChapterService chapterService;

    private final SecurityUtils securityUtils;

    @GetMapping("/tree")
    @ApiOperation("科目章节树（登录态聚合掌握率）")
    public Result<List<ChapterTreeVO>> tree(@RequestParam Long subjectId) {
        return Result.success(chapterService.tree(subjectId, securityUtils.getCurrentUserId()));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_admin', 'ROLE_system_admin', 'ROLE_content_editor')")
    @ApiOperation("新增章节")
    public Result<Long> create(@RequestBody @Validated ChapterDTO dto) {
        return Result.success(chapterService.createChapter(dto, securityUtils.getCurrentUserId()));
    }

    @PutMapping
    @PreAuthorize("hasAnyAuthority('ROLE_admin', 'ROLE_system_admin', 'ROLE_content_editor')")
    @ApiOperation("修改章节")
    public Result<Void> update(@RequestBody @Validated ChapterDTO dto) {
        chapterService.updateChapter(dto, securityUtils.getCurrentUserId());
        return Result.success();
    }

    @DeleteMapping("/{chapterId}")
    @PreAuthorize("hasAnyAuthority('ROLE_admin', 'ROLE_system_admin', 'ROLE_content_editor')")
    @ApiOperation("删除章节")
    public Result<Void> delete(@PathVariable Long chapterId) {
        chapterService.deleteChapter(chapterId);
        return Result.success();
    }

    @PostMapping("/assign-cards")
    @PreAuthorize("hasAnyAuthority('ROLE_admin', 'ROLE_system_admin', 'ROLE_content_editor')")
    @ApiOperation("批量归类卡片")
    public Result<Integer> assignCards(@RequestBody @Validated ChapterAssignDTO dto) {
        return Result.success(chapterService.assignCards(dto));
    }

    @PostMapping("/auto-match")
    @PreAuthorize("hasAnyAuthority('ROLE_admin', 'ROLE_system_admin', 'ROLE_content_editor')")
    @ApiOperation("标签自动匹配章节建议")
    public Result<List<ChapterAutoMatchVO>> autoMatch(@RequestBody @Validated ChapterAutoMatchDTO dto) {
        return Result.success(chapterService.autoMatch(dto));
    }
}
