package com.card.learn.module.content.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.module.content.model.dto.AuditCardQueryDTO;
import com.card.learn.module.content.model.dto.BatchAuditDTO;
import com.card.learn.module.content.model.dto.CardAuditDTO;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.content.model.vo.AuditResultVO;
import com.card.learn.module.content.model.vo.BizCardDraftVO;
import com.card.learn.module.content.model.vo.CardAuditVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端卡片审批控制器（审批临时表中的卡片）
 */
@RestController
@RequestMapping("/card/audit")
@Api(tags = "卡片审批管理")
@RequiredArgsConstructor
public class AdminCardController {

    private final IBizCardDraftService draftService;

    /**
     * 分页查询待审批卡片列表（从临时表查询）
     */
    @GetMapping("/page")
    @ApiOperation("分页查询待审批卡片")
    public Result<Page<CardAuditVO>> page(AuditCardQueryDTO queryDTO) {
        return Result.success(draftService.pagePendingDrafts(queryDTO));
    }

    /**
     * 获取卡片详情（用于审批查看）
     */
    @GetMapping("/{id}")
    @ApiOperation("获取卡片详情")
    public Result<BizCardDraftVO> getById(@PathVariable Long id) {
        BizCardDraftVO draft = draftService.getDraftVOById(id);
        if (draft == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }
        return Result.success(draft);
    }

    /**
     * 审批卡片（通过时迁移到正式表，拒绝时更新状态）
     * 返回：审批通过时返回正式卡片ID，拒绝时返回null
     */
    @PostMapping("/process")
    @ApiOperation("审批卡片")
    public Result<AuditResultVO> auditCard(@RequestBody @Validated CardAuditDTO dto) {
        Long cardId = draftService.auditDraftCard(dto);
        String msg = AppConstants.AUDIT_APPROVED.equals(dto.getAuditStatus())
                ? AppMessages.AUDIT_APPROVED
                : AppMessages.AUDIT_REJECTED;

        AuditResultVO result = new AuditResultVO();
        result.setCardId(cardId);
        result.setMessage(msg);

        return Result.success(result);
    }

    /**
     * 获取待审批卡片数量
     */
    @GetMapping("/pending/count")
    @ApiOperation("获取待审批卡片数量")
    public Result<Long> getPendingCount() {
        return Result.success(draftService.getPendingCount());
    }

    /**
     * 批量审批通过
     */
    @PostMapping("/batch/pass")
    @ApiOperation("批量审批通过")
    public Result<String> batchPass(@RequestBody List<Long> draftIds, BatchAuditDTO auditDTO) {
        return Result.success(draftService.batchAuditDrafts(draftIds, AppConstants.AUDIT_APPROVED, auditDTO));
    }

    /**
     * 批量审批拒绝
     */
    @PostMapping("/batch/reject")
    @ApiOperation("批量审批拒绝")
    public Result<String> batchReject(@RequestBody List<Long> draftIds, BatchAuditDTO auditDTO) {
        return Result.success(draftService.batchAuditDrafts(draftIds, AppConstants.AUDIT_REJECTED, auditDTO));
    }
}
