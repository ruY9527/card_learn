package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.dto.CardAuditDTO;
import com.card.learn.module.content.model.dto.CardBatchUpdateDTO;
import com.card.learn.module.content.model.dto.CardCreateDTO;
import com.card.learn.module.content.model.dto.CardQueryDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.vo.BizCardVO;
import com.card.learn.module.content.model.vo.CardAuditVO;
import com.card.learn.module.content.model.vo.CardVO;
import com.card.learn.module.content.model.vo.MyCardVO;

import java.time.LocalDateTime;

/**
 * 知识点卡片Service
 */
public interface IBizCardService extends IService<BizCard> {

    /**
     * 分页查询卡片列表
     */
    Page<BizCard> pageCards(CardQueryDTO queryDTO);

    /** 小程序卡片分页：状态/日期过滤下推到 SQL */
    Page<BizCard> selectMiniCards(Long subjectId, String frontContent, Long userId,
                                  String status, LocalDateTime startDate, LocalDateTime endDate,
                                  Integer pageNum, Integer pageSize, Long chapterId);

    /** 新增卡片（含 cardType/Cloze 语法校验） */
    Long validateAndSave(BizCard card);

    /** 更新卡片（含 cardType/Cloze 语法校验） */
    void validateAndUpdate(BizCard card);

    /**
     * 分页查询卡片列表（包含科目名称）
     */
    Page<CardVO> pageCardsWithSubjectName(CardQueryDTO queryDTO);

    /**
     * 用户录入卡片（待审批状态）
     */
    Long createCardByUser(CardCreateDTO dto);

    /**
     * 分页查询待审批卡片列表
     */
    Page<CardAuditVO> pagePendingCards(String auditStatus, Integer pageNum, Integer pageSize);

    /**
     * 审批卡片
     */
    void auditCard(CardAuditDTO dto);

    /**
     * 获取用户录入的卡片列表（我的卡片）
     */
    Page<MyCardVO> pageMyCards(Long createBy, Integer pageNum, Integer pageSize);

    /**
     * 获取待审批卡片数量
     */
    long getPendingCount();

    /**
     * 用户修改自己的卡片（仅限待审批状态）
     */
    void updateMyCard(Long cardId, CardCreateDTO dto, Long createBy);

    /**
     * 用户删除自己的卡片（仅限待审批状态）
     */
    void deleteMyCard(Long cardId, Long createBy);

    /**
     * 根据主键查询卡片VO（对外返回用，避免直接暴露实体）
     */
    BizCardVO getCardVOById(Long cardId);

    /**
     * 批量治理卡片（章节归类 / 难度调整 / 标签追加与覆盖 / 批量删除，v7.3）
     */
    int batchOperate(CardBatchUpdateDTO dto);

}