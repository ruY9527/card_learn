package com.card.learn.module.learning.smartfilter;

import com.card.learn.common.constant.StudyStatus;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.SmartFilterCardVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 多维动态筛卡结果内存过滤器（v3.3 纯计算组件）
 * <p>
 * 难度、科目、章节、题型等条件由服务层以 MyBatis-Plus 参数化 LambdaQueryWrapper 下推，
 * 本组件仅对用户进度派生的状态维度（unlearned / weak / fuzzy / all）做安全内存过滤，
 * 并按难度降序、卡片 ID 升序输出，最后按 limit 截断。无 Spring 依赖，便于单元测试。
 */
public final class SmartFilterCardMatcher {

    private SmartFilterCardMatcher() {
    }

    public static List<SmartFilterCardVO> match(List<BizCard> cards,
                                                Map<Long, BizUserProgress> progressByCardId,
                                                String statusFilter,
                                                int limit) {
        List<SmartFilterCardVO> out = new ArrayList<SmartFilterCardVO>();
        if (cards == null || cards.isEmpty() || limit <= 0) {
            return out;
        }
        Map<Long, BizUserProgress> progressMap = progressByCardId == null
                ? Collections.<Long, BizUserProgress>emptyMap() : progressByCardId;
        String filter = statusFilter == null ? "all" : statusFilter.trim().toLowerCase();

        for (BizCard card : cards) {
            if (card == null || card.getCardId() == null) {
                continue;
            }
            BizUserProgress progress = progressMap.get(card.getCardId());
            if (!matchesStatus(progress, filter)) {
                continue;
            }
            SmartFilterCardVO vo = new SmartFilterCardVO();
            vo.setCardId(card.getCardId());
            vo.setSubjectId(card.getSubjectId());
            vo.setChapterId(card.getChapterId());
            vo.setCardType(card.getCardType() == null ? "QA" : card.getCardType());
            vo.setFrontContent(card.getFrontContent());
            vo.setBackContent(card.getBackContent());
            vo.setDifficultyLevel(card.getDifficultyLevel() == null ? 3 : card.getDifficultyLevel());
            vo.setStatus(progress == null || progress.getStatus() == null
                    ? StudyStatus.UNLEARNED.getCode() : progress.getStatus());
            vo.setFailStreak(progress == null || progress.getFailStreak() == null
                    ? 0 : progress.getFailStreak());
            vo.setClozeCount(ClozeSyntaxUtil.countBlanks(card.getFrontContent()));
            out.add(vo);
        }

        Collections.sort(out, (a, b) -> {
            int byDiff = Integer.compare(b.getDifficultyLevel(), a.getDifficultyLevel());
            if (byDiff != 0) {
                return byDiff;
            }
            return Long.compare(a.getCardId(), b.getCardId());
        });
        return out.size() > limit ? new ArrayList<SmartFilterCardVO>(out.subList(0, limit)) : out;
    }

    private static boolean matchesStatus(BizUserProgress progress, String filter) {
        if ("all".equals(filter)) {
            return true;
        }
        int status = progress == null || progress.getStatus() == null
                ? StudyStatus.UNLEARNED.getCode() : progress.getStatus();
        int failStreak = progress == null || progress.getFailStreak() == null
                ? 0 : progress.getFailStreak();
        if ("unlearned".equals(filter)) {
            return status == StudyStatus.UNLEARNED.getCode();
        }
        if ("fuzzy".equals(filter)) {
            return status == StudyStatus.VAGUE.getCode();
        }
        if ("weak".equals(filter)) {
            // 不熟：连续失败 >= 1 或处于未学/模糊（与错题本归集口径一致）
            return failStreak >= 1 || status == StudyStatus.UNLEARNED.getCode()
                    || status == StudyStatus.VAGUE.getCode();
        }
        return true;
    }
}
