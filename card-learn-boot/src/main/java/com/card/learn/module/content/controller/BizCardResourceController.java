package com.card.learn.module.content.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.dto.UrlPreviewDTO;
import com.card.learn.module.content.model.vo.CardResourceVO;
import com.card.learn.module.content.model.vo.UrlPreviewVO;
import com.card.learn.module.content.service.IBizCardResourceService;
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
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 卡片扩展资料（文章 / 视频 / 官方文档外链）控制器（v6.7）
 */
@RestController
@RequestMapping("/card")
@Api(tags = "卡片扩展资料管理")
@RequiredArgsConstructor
public class BizCardResourceController {

    private final IBizCardResourceService cardResourceService;
    private final SecurityUtils securityUtils;

    @GetMapping("/{cardId}/resources")
    @ApiOperation("查询卡片可见扩展资料（公共精选 + 个人补充）")
    public Result<List<CardResourceVO>> listByCardId(@PathVariable Long cardId) {
        return Result.success(cardResourceService.listVisibleResources(
                cardId, securityUtils.getCurrentUserId(), securityUtils.isAdmin()));
    }

    @PostMapping("/{cardId}/resources")
    @ApiOperation("为卡片添加文章/视频扩展资料")
    public Result<CardResourceVO> addResource(@PathVariable Long cardId,
                                              @RequestBody @Valid CardResourceDTO dto) {
        return Result.success(cardResourceService.addResource(
                cardId, dto, securityUtils.getCurrentUserId(), securityUtils.isAdmin()));
    }

    @PutMapping("/resources/{resourceId}")
    @ApiOperation("更新卡片扩展资料")
    public Result<CardResourceVO> updateResource(@PathVariable Long resourceId,
                                                 @RequestBody @Valid CardResourceDTO dto) {
        return Result.success(cardResourceService.updateResource(
                resourceId, dto, securityUtils.getCurrentUserId(), securityUtils.isAdmin()));
    }

    @DeleteMapping("/resources/{resourceId}")
    @ApiOperation("删除卡片扩展资料")
    public Result<Void> deleteResource(@PathVariable Long resourceId) {
        cardResourceService.deleteResource(
                resourceId, securityUtils.getCurrentUserId(), securityUtils.isAdmin());
        return Result.success();
    }

    @PostMapping("/resources/preview-url")
    @ApiOperation("安全探测 URL 并提取标题/平台/时间戳/摘要预览")
    public Result<UrlPreviewVO> previewUrl(@RequestBody @Valid UrlPreviewDTO dto) {
        return Result.success(cardResourceService.previewUrl(dto.getUrl()));
    }

    @PostMapping("/resources/{resourceId}/fetch-summary")
    @ApiOperation("抓取并刷新扩展资料摘要与连通性状态")
    public Result<CardResourceVO> fetchSummary(@PathVariable Long resourceId) {
        return Result.success(cardResourceService.refreshSummary(
                resourceId, securityUtils.getCurrentUserId(), securityUtils.isAdmin()));
    }
}
