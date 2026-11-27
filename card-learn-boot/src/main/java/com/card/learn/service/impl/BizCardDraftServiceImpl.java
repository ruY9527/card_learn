package com.card.learn.service.impl;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.AppMessages;
import com.card.learn.dto.AuditCardQueryDTO;
import com.card.learn.dto.CardAuditDTO;
import com.card.learn.dto.CardCreateDTO;
import com.card.learn.dto.MyCardQueryDTO;
import com.card.learn.entity.BizCard;
import com.card.learn.entity.BizCardDraft;
import com.card.learn.entity.BizCardTag;
import com.card.learn.entity.BizCardAuditLog;
import com.card.learn.entity.BizTag;
import com.card.learn.mapper.BizCardDraftMapper;
import com.card.learn.mapper.BizCardMapper;
import com.card.learn.service.IBizCardDraftService;
import com.card.learn.service.IBizCardService;
import com.card.learn.service.IBizCardTagService;
import com.card.learn.service.IBizTagService;
import com.card.learn.service.IBizCardAuditLogService;
import com.card.learn.vo.CardAuditVO;
import com.card.learn.vo.MyCardVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户录入卡片临时表Service实现
 */
@Service
public class BizCardDraftServiceImpl extends ServiceImpl<BizCardDraftMapper, BizCardDraft> implements IBizCardDraftService {

    @Autowired
    private BizCardDraftMapper draftMapper;

    @Autowired
    private IBizCardService cardService;

    @Autowired
    private IBizCardTagService cardTagService;

    @Autowired
    private IBizTagService tagService;

    @Autowired
    private IBizCardAuditLogService auditLogService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDraftCard(CardCreateDTO dto) {
        // 创建临时卡片
        BizCardDraft draft = new BizCardDraft();
        draft.setSubjectId(dto.getSubjectId());
        draft.setFrontContent(dto.getFrontContent());
        draft.setBackContent(dto.getBackContent());
        draft.setDifficultyLevel(dto.getDifficultyLevel() != null ? dto.getDifficultyLevel() : 2);
        draft.setCreateBy(dto.getCreateBy());
        draft.setAuditStatus("0"); // 待审批
        
        // 将标签ID列表存为JSON字符串
        if (!CollectionUtils.isEmpty(dto.getTagIds())) {
            draft.setTagIds(JSON.toJSONString(dto.getTagIds()));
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
                    List<Long> tagIds = JSON.parseArray(draft.getTagIds(), Long.class);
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
            throw new RuntimeException(AppMessages.DRAFT_CARD_NOT_FOUND);
        }
        
        // 只有待审批状态的卡片才能审批
        if (!"0".equals(draft.getAuditStatus())) {
            throw new RuntimeException(AppMessages.CARD_ALREADY_AUDITED);
        }
        
        Long cardId = null;
        
        if ("1".equals(dto.getAuditStatus())) {
            // 审批通过 - 创建正式卡片
            BizCard card = new BizCard();
            card.setSubjectId(draft.getSubjectId());
            card.setFrontContent(draft.getFrontContent());
            card.setBackContent(draft.getBackContent());
            card.setDifficultyLevel(draft.getDifficultyLevel());
            card.setAuditStatus("1"); // 已通过
            card.setCreateBy(draft.getCreateBy());
            card.setCreateTime(LocalDateTime.now());
            
            cardService.save(card);
            cardId = card.getCardId();
            
            // 设置标签关联
            if (draft.getTagIds() != null) {
                List<Long> tagIds = JSON.parseArray(draft.getTagIds(), Long.class);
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
                throw new RuntimeException(AppMessages.CARD_ALREADY_AUDITED);
            }
            
            // 记录审批日志
            auditLogService.saveAuditLog(draft.getDraftId(), cardId, "1", dto.getAuditUserId(), dto.getAuditRemark());
            
        } else if ("2".equals(dto.getAuditStatus())) {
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
                throw new RuntimeException(AppMessages.CARD_ALREADY_AUDITED);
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
            throw new RuntimeException(AppMessages.DRAFT_CARD_NOT_FOUND);
        }
        
        // 校验是否是用户自己的卡片
        if (!draft.getCreateBy().equals(createBy)) {
            throw new RuntimeException(AppMessages.CARD_NO_PERMISSION_EDIT);
        }
        
        // 只有待审批状态的卡片才能修改
        if (!"0".equals(draft.getAuditStatus())) {
            throw new RuntimeException(AppMessages.CARD_ONLY_PENDING_EDIT);
        }
        
        draft.setSubjectId(dto.getSubjectId());
        draft.setFrontContent(dto.getFrontContent());
        draft.setBackContent(dto.getBackContent());
        draft.setDifficultyLevel(dto.getDifficultyLevel());
        draft.setUpdateTime(LocalDateTime.now());
        
        // 更新标签：传 null 表示不改动，传空列表表示清空标签
        if (dto.getTagIds() != null) {
            draft.setTagIds(dto.getTagIds().isEmpty() ? null : JSON.toJSONString(dto.getTagIds()));
        }
        
        updateById(draft);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMyDraftCard(Long draftId, Long createBy) {
        BizCardDraft draft = getById(draftId);
        if (draft == null) {
            throw new RuntimeException(AppMessages.DRAFT_CARD_NOT_FOUND);
        }
        
        // 校验是否是用户自己的卡片
        if (!draft.getCreateBy().equals(createBy)) {
            throw new RuntimeException(AppMessages.CARD_NO_PERMISSION_DELETE);
        }
        
        // 只有待审批状态的卡片才能删除
        if (!"0".equals(draft.getAuditStatus())) {
            throw new RuntimeException(AppMessages.CARD_ONLY_PENDING_DELETE);
        }
        
        removeById(draftId);
    }

}
