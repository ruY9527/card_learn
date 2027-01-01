package com.card.learn.module.content.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.content.event.CardDeletedEvent;
import com.card.learn.module.content.model.dto.CardBatchUpdateDTO;
import com.card.learn.module.content.model.dto.CardQueryDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.vo.BizCardVO;
import com.card.learn.module.content.model.vo.BizTagVO;
import com.card.learn.module.content.model.vo.CardVO;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 知识点卡片控制器
 */
@RestController
@RequestMapping("/card")
@Api(tags = "知识点卡片管理")
@RequiredArgsConstructor
public class BizCardController {

    private final IBizCardService cardService;
    private final ApplicationEventPublisher eventPublisher;

    private final IBizCardTagService cardTagService;

    @GetMapping("/page")
    @ApiOperation("分页查询卡片")
    public Result<Page<CardVO>> page(CardQueryDTO queryDTO) {
        return Result.success(cardService.pageCardsWithSubjectName(queryDTO));
    }

    @GetMapping("/{id}")
    @ApiOperation("获取卡片详情")
    public Result<BizCardVO> getById(@PathVariable Long id) {
        return Result.success(cardService.getCardVOById(id));
    }

    @GetMapping("/{id}/tags")
    @ApiOperation("获取卡片的标签列表")
    public Result<List<BizTagVO>> getCardTags(@PathVariable Long id) {
        return Result.success(cardTagService.listTagVOsByCardId(id));
    }

    @PostMapping
    @ApiOperation("新增卡片")
    @PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin','ROLE_content_editor')")
    public Result<Long> save(@RequestBody @Validated BizCard card) {
        return Result.success(cardService.validateAndSave(card));
    }

    @PutMapping
    @ApiOperation("更新卡片")
    @PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin','ROLE_content_editor')")
    public Result<Void> update(@RequestBody @Validated BizCard card) {
        cardService.validateAndUpdate(card);
        return Result.success();
    }

    @PutMapping("/{id}/tags")
    @ApiOperation("设置卡片的标签")
    @PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin','ROLE_content_editor')")
    public Result<Void> setCardTags(@PathVariable Long id, @RequestBody List<Long> tagIds) {
        cardTagService.setCardTags(id, tagIds);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @ApiOperation("删除卡片")
    @PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin','ROLE_content_editor')")
    public Result<Void> delete(@PathVariable Long id) {
        cardService.removeById(id);
        eventPublisher.publishEvent(new CardDeletedEvent(id));
        return Result.success();
    }

    @PostMapping("/batch")
    @ApiOperation("批量治理卡片（章节/难度/标签/删除，v7.3）")
    @PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin','ROLE_content_editor')")
    public Result<Integer> batchOperate(@RequestBody CardBatchUpdateDTO dto) {
        return Result.success(cardService.batchOperate(dto));
    }

}
