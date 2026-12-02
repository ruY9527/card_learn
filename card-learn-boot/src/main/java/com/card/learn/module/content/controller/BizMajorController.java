package com.card.learn.module.content.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.content.model.dto.MajorQueryDTO;
import com.card.learn.module.content.model.entity.BizMajor;
import com.card.learn.module.content.model.vo.BizMajorVO;
import com.card.learn.module.content.service.IBizMajorService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 专业管理控制器
 */
@RestController
@RequestMapping("/major")
@Api(tags = "专业管理")
@RequiredArgsConstructor
public class BizMajorController {

    private final IBizMajorService majorService;

    @GetMapping("/list")
    @ApiOperation("获取专业列表")
    public Result<List<BizMajorVO>> list() {
        return Result.success(majorService.listMajorVOs());
    }

    @GetMapping("/page")
    @ApiOperation("分页查询专业列表")
    public Result<Page<BizMajorVO>> page(MajorQueryDTO queryDTO) {
        return Result.success(majorService.pageMajorVOs(queryDTO));
    }

    @PostMapping
    @ApiOperation("新增专业")
    public Result<Void> save(@RequestBody @Validated BizMajor major) {
        majorService.save(major);
        return Result.success();
    }

    @PutMapping
    @ApiOperation("更新专业")
    public Result<Void> update(@RequestBody @Validated BizMajor major) {
        majorService.updateById(major);
        return Result.success();
    }

    @DeleteMapping("/{id:\\d+}")
    @ApiOperation("删除专业")
    public Result<Void> delete(@PathVariable Long id) {
        majorService.removeById(id);
        return Result.success();
    }

}
