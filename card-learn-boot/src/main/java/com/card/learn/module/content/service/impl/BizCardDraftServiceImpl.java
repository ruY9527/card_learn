package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.content.model.dto.AuditCardQueryDTO;
import com.card.learn.module.content.model.dto.BatchAuditDTO;
import com.card.learn.module.content.model.dto.CardAuditDTO;
import com.card.learn.module.content.model.dto.CardCreateDTO;
import com.card.learn.module.content.model.dto.MyCardQueryDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.mapper.BizCardDraftMapper;
import com.card.learn.module.content.service.IBizCardAuditLogService;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.content.model.vo.BizCardDraftVO;
import com.card.learn.module.content.model.vo.CardAuditVO;
import com.card.learn.module.content.model.vo.MyCardVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.common.constant.CardType;
import com.card.learn.module.content.util.ClozeSyntaxUtil;

/**
 * 用户录入卡片临时表Service实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BizCardDraftServiceImpl extends ServiceImpl<BizCardDraftMapper, BizCardDraft> implements IBizCardDraftService {

    private final BizCardDraftMapper draftMapper;
    private final IBizCardService cardService;
    private final IBizCardTagService cardTagService;
    private final IBizTagService tagService;
    private final IBizCardAuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDraftCard(CardCreateDTO dto) {
        // 创建临时卡片
        BizCardDraft draft = new BizCardDraft();
        draft.setSubjectId(dto.getSubjectId());
        draft.setChapterId(dto.getChapterId());
        draft.setCardType(CardType.fromCode(dto.getCardType()).getCode());
        draft.setFrontContent(dto.getFrontContent());
        draft.setBackContent(dto.getBackContent());
        draft.setDifficultyLevel(dto.getDifficultyLevel() != null ? dto.getDifficultyLevel() : 2);
        ClozeSyntaxUtil.validateClozeContent(dto.getFrontContent(), draft.getCardType());
        draft.setCreateBy(dto.getCreateBy());
        draft.setAuditStatus("0"); // 待审批
        
        // 将标签ID列表存为JSON字符串
        if (!CollectionUtils.isEmpty(dto.getTagIds())) {
            draft.setTagIds(toJson(dto.getTagIds()));
        }
        
        draft.setCreateTime(LocalDateTime.now());
        
        save(draft);
        
        return draft.getDraftId();
    }

    @Override
    public Page<CardAuditVO> pagePendingDrafts(AuditCardQueryDTO queryDTO) {
        Page<CardAuditVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        Page<CardAuditVO> result = draftMapper.selectPendingDrafts(page, queryDTO.getAuditStatus());
        
        // 解析标签信息
        if (!CollectionUtils.isEmpty(result.getRecords())) {
            for (CardAuditVO vo : result.getRecords()) {
                // 从draftId对应的记录中获取tagIds
                BizCardDraft draft = getById(vo.getCardId()); // 注意：这里cardId实际是draftId
                if (draft != null && draft.getTagIds() != null) {
                    List<Long> tagIds = parseLongList(draft.getTagIds());
                    if (!CollectionUtils.isEmpty(tagIds)) {
                        // 修复：应查询标签主表 biz_tag 获取真实标签名（原查 biz_card_tag 关联表只有 tagId）
                        List<String> tagNames = tagService.lambdaQuery()
                                .in(BizTag::getTagId, tagIds)
                                .list()
                                .stream()
                                .map(BizTag::getTagName)
                                .collect(Collectors.toList());
                        vo.setTags(tagNames);
                    }
                }
            }
        }
        
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long auditDraftCard(CardAuditDTO dto) {
        BizCardDraft draft = getById(dto.getCardId());
        if (draft == null) {
            throw new BusinessException(AppMessages.DRAFT_CARD_NOT_FOUND);
        }
        
        // 只有待审批状态的卡片才能审批
        if (!CardAuditStatus.isPending(draft.getAuditStatus())) {
            throw new BusinessException(AppMessages.CARD_ALREADY_AUDITED);
        }
        
        Long cardId = null;
        
        if (CardAuditStatus.isApproved(dto.getAuditStatus())) {
            // 审批通过 - 创建正式卡片
            BizCard card = new BizCard();
            card.setSubjectId(draft.getSubjectId());
            card.setChapterId(draft.getChapterId());
            card.setCardType(CardType.fromCode(draft.getCardType()).getCode());
            card.setFrontContent(draft.getFrontContent());
            card.setBackContent(draft.getBackContent());
            card.setDifficultyLevel(draft.getDifficultyLevel());
            ClozeSyntaxUtil.validateClozeContent(card.getFrontContent(), card.getCardType());
            card.setAuditStatus("1"); // 已通过
            card.setCreateBy(draft.getCreateBy());
            card.setCreateTime(LocalDateTime.now());
            
            cardService.save(card);
            cardId = card.getCardId();
            
            // 设置标签关联
            if (draft.getTagIds() != null) {
                List<Long> tagIds = parseLongList(draft.getTagIds());
                if (!CollectionUtils.isEmpty(tagIds)) {
                    cardTagService.setCardTags(cardId, tagIds);
                }
            }
            
            // 条件更新：仅当仍为待审批时置为通过，防止并发重复审批重复建正式卡
            LambdaUpdateWrapper<BizCardDraft> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(BizCardDraft::getDraftId, draft.getDraftId())
                    .eq(BizCardDraft::getAuditStatus, "0")
                    .set(BizCardDraft::getAuditStatus, "1")
                    .set(BizCardDraft::getAuditUserId, dto.getAuditUserId())
                    .set(BizCardDraft::getAuditTime, LocalDateTime.now())
                    .set(BizCardDraft::getAuditRemark, dto.getAuditRemark())
                    .set(BizCardDraft::getUpdateTime, LocalDateTime.now());
            if (draftMapper.update(null, updateWrapper) == 0) {
                throw new BusinessException(AppMessages.CARD_ALREADY_AUDITED);
            }
            
            // 记录审批日志
            auditLogService.saveAuditLog(draft.getDraftId(), cardId, "1", dto.getAuditUserId(), dto.getAuditRemark());
            
        } else if (CardAuditStatus.isRejected(dto.getAuditStatus())) {
            // 审批拒绝 - 条件更新，仅待审批可改
            LambdaUpdateWrapper<BizCardDraft> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(BizCardDraft::getDraftId, draft.getDraftId())
                    .eq(BizCardDraft::getAuditStatus, "0")
                    .set(BizCardDraft::getAuditStatus, "2")
                    .set(BizCardDraft::getAuditUserId, dto.getAuditUserId())
                    .set(BizCardDraft::getAuditTime, LocalDateTime.now())
                    .set(BizCardDraft::getAuditRemark, dto.getAuditRemark())
                    .set(BizCardDraft::getUpdateTime, LocalDateTime.now());
            if (draftMapper.update(null, updateWrapper) == 0) {
                throw new BusinessException(AppMessages.CARD_ALREADY_AUDITED);
            }
            
            // 记录审批日志
            auditLogService.saveAuditLog(draft.getDraftId(), null, "2", dto.getAuditUserId(), dto.getAuditRemark());
        }
        
        return cardId;
    }

    @Override
    public Page<MyCardVO> pageMyDrafts(Long createBy, MyCardQueryDTO queryDTO) {
        Page<MyCardVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return draftMapper.selectMyDrafts(page, createBy, queryDTO.getAuditStatus());
    }

    @Override
    public String batchAuditDrafts(List<Long> draftIds, String auditStatus, BatchAuditDTO auditDTO) {
        int successCount = 0;
        int failCount = 0;
        if (draftIds != null) {
            for (Long draftId : draftIds) {
                CardAuditDTO dto = new CardAuditDTO();
                dto.setCardId(draftId);
                dto.setAuditStatus(auditStatus);
                dto.setAuditUserId(auditDTO == null ? null : auditDTO.getAuditUserId());
                dto.setAuditRemark(auditDTO == null ? null : auditDTO.getAuditRemark());
                try {
                    auditDraftCard(dto);
                    successCount++;
                } catch (RuntimeException e) {
                    failCount++;
                    log.warn("批量审批失败, draftId={}, auditStatus={}, 原因: {}", draftId, auditStatus, e.getMessage());
                }
            }
        }

        String template = AppConstants.AUDIT_APPROVED.equals(auditStatus)
                ? AppMessages.BATCH_APPROVE_TEMPLATE
                : AppMessages.BATCH_REJECT_TEMPLATE;
        if (failCount > 0) {
            return String.format(template + "，失败%d张", successCount, failCount);
        }
        return String.format(template, successCount);
    }

    @Override
    public long getPendingCount() {
        return lambdaQuery()
                .eq(BizCardDraft::getAuditStatus, "0")
                .count();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMyDraftCard(Long draftId, CardCreateDTO dto, Long createBy) {
        BizCardDraft draft = getById(draftId);
        if (draft == null) {
            throw new BusinessException(AppMessages.DRAFT_CARD_NOT_FOUND);
        }
        
        // 校验是否是用户自己的卡片
        if (!draft.getCreateBy().equals(createBy)) {
            throw new BusinessException(AppMessages.CARD_NO_PERMISSION_EDIT);
        }
        
        // 只有待审批状态的卡片才能修改
        if (!CardAuditStatus.isPending(draft.getAuditStatus())) {
            throw new BusinessException(AppMessages.CARD_ONLY_PENDING_EDIT);
        }
        
        draft.setSubjectId(dto.getSubjectId());
        if (dto.getChapterId() != null) {
            draft.setChapterId(dto.getChapterId());
        }
        draft.setCardType(CardType.fromCode(dto.getCardType() == null ? draft.getCardType() : dto.getCardType()).getCode());
        draft.setFrontContent(dto.getFrontContent());
        draft.setBackContent(dto.getBackContent());
        draft.setDifficultyLevel(dto.getDifficultyLevel());
        draft.setUpdateTime(LocalDateTime.now());
        ClozeSyntaxUtil.validateClozeContent(dto.getFrontContent(), draft.getCardType());
        
        // 更新标签：传 null 表示不改动，传空列表表示清空标签
        if (dto.getTagIds() != null) {
            draft.setTagIds(dto.getTagIds().isEmpty() ? null : toJson(dto.getTagIds()));
        }
        
        updateById(draft);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMyDraftCard(Long draftId, Long createBy) {
        BizCardDraft draft = getById(draftId);
        if (draft == null) {
            throw new BusinessException(AppMessages.DRAFT_CARD_NOT_FOUND);
        }
        
        // 校验是否是用户自己的卡片
        if (!draft.getCreateBy().equals(createBy)) {
            throw new BusinessException(AppMessages.CARD_NO_PERMISSION_DELETE);
        }
        
        // 只有待审批状态的卡片才能删除
        if (!CardAuditStatus.isPending(draft.getAuditStatus())) {
            throw new BusinessException(AppMessages.CARD_ONLY_PENDING_DELETE);
        }
        
        removeById(draftId);
    }

    @Override
    public BizCardDraftVO getDraftVOById(Long draftId) {
        return BeanConvertUtil.convert(getById(draftId), BizCardDraftVO.class);
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("序列化草稿标签失败: {}", e.getMessage(), e);
            throw new BusinessException("标签序列化失败");
        }
    }

    private List<Long> parseLongList(String json) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (Exception e) {
            log.warn("解析草稿标签 JSON 失败: {}", json, e);
            return Collections.emptyList();
        }
    }

}
