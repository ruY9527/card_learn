package com.card.learn.module.learning.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.FavoriteRemarkDTO;
import com.card.learn.module.learning.model.dto.FavoriteToggleDTO;
import com.card.learn.module.learning.model.vo.FavoriteCardVO;
import com.card.learn.module.learning.model.vo.FavoriteCheckVO;
import com.card.learn.module.learning.model.vo.FavoriteExportVO;
import com.card.learn.module.learning.model.vo.FavoriteToggleVO;
import com.card.learn.module.learning.service.IFavoriteService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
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
 * 用户收藏夹控制器（身份一律取自 SecurityUtils）
 */
@RestController
@RequestMapping("/learning/favorite")
@Api(tags = "用户收藏夹")
@RequiredArgsConstructor
public class FavoriteController {

    private final IFavoriteService favoriteService;

    private final SecurityUtils securityUtils;

    @PostMapping("/toggle")
    @ApiOperation("切换收藏状态")
    public Result<FavoriteToggleVO> toggle(@RequestBody @Validated FavoriteToggleDTO dto) {
        return Result.success(favoriteService.toggle(securityUtils.getCurrentUserId(), dto));
    }

    @GetMapping("/check")
    @ApiOperation("批量检查收藏状态")
    public Result<List<FavoriteCheckVO>> check(@RequestParam String cardIds) {
        return Result.success(favoriteService.check(securityUtils.getCurrentUserId(), cardIds));
    }

    @GetMapping("/list")
    @ApiOperation("分页查询收藏夹")
    public Result<Page<FavoriteCardVO>> list(@RequestParam(required = false) Long subjectId,
                                             @RequestParam(defaultValue = "1") Integer pageNum,
                                             @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(favoriteService.list(securityUtils.getCurrentUserId(), subjectId, pageNum, pageSize));
    }

    @PutMapping("/{cardId}/remark")
    @ApiOperation("更新本人收藏卡片备注（v3.8，≤200 字符）")
    public Result<Void> updateRemark(@PathVariable Long cardId,
                                     @RequestBody(required = false) FavoriteRemarkDTO dto) {
        favoriteService.updateRemark(securityUtils.getCurrentUserId(), cardId, dto == null ? null : dto.getRemark());
        return Result.success();
    }

    @GetMapping("/export")
    @ApiOperation("导出当前用户收藏夹为 Markdown 复盘清单（v4.1）")
    public Result<FavoriteExportVO> export(@RequestParam(required = false) Long subjectId) {
        return Result.success(favoriteService.exportMarkdown(securityUtils.getCurrentUserId(), subjectId));
    }
}
