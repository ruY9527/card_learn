package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.dto.AuditCardQueryDTO;
import com.card.learn.module.content.model.dto.BatchAuditDTO;
import com.card.learn.module.content.model.dto.CardAuditDTO;
import com.card.learn.module.content.model.dto.CardCreateDTO;
import com.card.learn.module.content.model.dto.MyCardQueryDTO;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.content.model.vo.BizCardDraftVO;
import com.card.learn.module.content.model.vo.CardAuditVO;
import com.card.learn.module.content.model.vo.MyCardVO;

import java.util.List;

/**
 * 用户录入卡片临时表Service
 */
public interface IBizCardDraftService extends IService<BizCardDraft> {

    /**
     * 用户录入卡片（存入临时表，待审批）
     */
    Long createDraftCard(CardCreateDTO dto);

    /**
     * 分页查询待审批卡片列表
     */
    Page<CardAuditVO> pagePendingDrafts(AuditCardQueryDTO queryDTO);

    /**
     * 审批卡片（通过时迁移到正式表，拒绝时更新状态）
     */
    Long auditDraftCard(CardAuditDTO dto);

    /**
     * 批量审批卡片（逐条处理，单条失败不影响其余）
     *
     * @param draftIds    待审批的草稿ID列表
     * @param auditStatus 审批状态（1=通过，2=拒绝）
     * @param auditDTO    审批人及备注
     * @return 面向用户的批量结果文案
     */
    String batchAuditDrafts(List<Long> draftIds, String auditStatus, BatchAuditDTO auditDTO);

    /**
     * 获取用户录入的卡片列表（我的卡片）
     */
    Page<MyCardVO> pageMyDrafts(Long createBy, MyCardQueryDTO queryDTO);

    /**
     * 获取待审批卡片数量
     */
    long getPendingCount();

    /**
     * 用户修改自己的卡片（仅限待审批状态）
     */
    void updateMyDraftCard(Long draftId, CardCreateDTO dto, Long createBy);

    /**
     * 用户删除自己的卡片（仅限待审批状态）
     */
    void deleteMyDraftCard(Long draftId, Long createBy);

    /**
     * 根据主键查询草稿VO（对外返回用，避免直接暴露实体）
     */
    BizCardDraftVO getDraftVOById(Long draftId);

}
