package com.card.learn.module.content.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.content.model.dto.TagQueryDTO;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.BizTagVO;
import com.card.learn.module.content.model.vo.TagVO;
import com.card.learn.module.content.service.IBizTagService;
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

import java.util.List;

/**
 * 标签管理控制器
 */
@RestController
@RequestMapping("/tag")
@Api(tags = "标签管理")
@RequiredArgsConstructor
public class BizTagController {

    private final IBizTagService tagService;

    @GetMapping("/page")
    @ApiOperation("分页查询标签")
    public Result<Page<TagVO>> page(TagQueryDTO queryDTO) {
        return Result.success(tagService.pageTags(queryDTO));
    }

    @GetMapping("/list")
    @ApiOperation("获取标签列表（不分页，用于下拉选择）")
    public Result<List<BizTagVO>> list(@RequestParam(required = false) Long subjectId) {
        return Result.success(tagService.listTagVOs(subjectId));
    }

    @PostMapping
    @ApiOperation("新增标签")
    public Result<Void> save(@RequestBody @Validated BizTag tag) {
        tagService.createTag(tag);
        return Result.success();
    }

    @PutMapping
    @ApiOperation("更新标签")
    public Result<Void> update(@RequestBody @Validated BizTag tag) {
        tagService.modifyTag(tag);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @ApiOperation("删除标签")
    public Result<Void> delete(@PathVariable Long id) {
        tagService.removeById(id);
        return Result.success();
    }

}
