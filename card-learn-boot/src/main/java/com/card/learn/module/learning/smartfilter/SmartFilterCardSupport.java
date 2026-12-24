package com.card.learn.module.learning.smartfilter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.SmartFilterCardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 多维动态筛卡查询支撑组件（v3.3）
 * <p>
 * 所有卡片维度过滤条件以 MyBatis-Plus 参数化 LambdaQueryWrapper 下推，严禁 SQL 拼接；
 * 用户进度取自 SecurityUtils 解析出的 userId，仅返回当前登录用户自己的进度关联状态。
 */
@Component
@RequiredArgsConstructor
public class SmartFilterCardSupport {

    /** 内存状态过滤前的候选卡片上限（常量，非用户输入） */
    private static final int CANDIDATE_CAP = 1000;

    private final IBizCardService cardService;
    private final BizUserProgressMapper progressMapper;

    public List<SmartFilterCardVO> smartFilter(Long userId, Long subjectId, Long chapterId,
                                               Integer minDifficulty, String cardType,
                                               String statusFilter, Integer limit) {
        Preconditions.requireUser(userId);
        int safeLimit = limit == null ? 20 : Math.max(1, Math.min(100, limit));
        Integer safeDifficulty = minDifficulty == null ? null : Math.max(1, Math.min(5, minDifficulty));
        String safeCardType = normalizeCardType(cardType);

        List<BizCard> candidates = cardService.lambdaQuery()
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .eq(subjectId != null, BizCard::getSubjectId, subjectId)
                .eq(chapterId != null, BizCard::getChapterId, chapterId)
                .ge(safeDifficulty != null, BizCard::getDifficultyLevel, safeDifficulty)
                .eq(safeCardType != null, BizCard::getCardType, safeCardType)
                .orderByDesc(BizCard::getDifficultyLevel)
                .orderByAsc(BizCard::getCardId)
                .last("LIMIT " + CANDIDATE_CAP)
                .list();

        Map<Long, BizUserProgress> progressMap = new HashMap<Long, BizUserProgress>();
        List<BizUserProgress> progresses = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));
        if (progresses != null) {
            for (BizUserProgress p : progresses) {
                if (p != null && p.getCardId() != null) {
                    progressMap.put(p.getCardId(), p);
                }
            }
        }
        return SmartFilterCardMatcher.match(candidates, progressMap, statusFilter, safeLimit);
    }

    private String normalizeCardType(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String value = raw.trim().toUpperCase();
        if ("QA".equals(value) || "CLOZE".equals(value)) {
            return value;
        }
        return null;
    }
}
