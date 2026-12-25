package com.card.learn.module.learning.support;

import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 小程序学习统计与历史聚合辅助组件（v4.1 从 MiniLearningServiceImpl 解压）
 */
@Component
@RequiredArgsConstructor
public class MiniLearningStatsSupport {

    private final IBizSubjectService subjectService;
    private final IBizUserProgressService progressService;
    private final IBizStudyHistoryService studyHistoryService;
    private final ISysUserService userService;

    /**
     * 统计指定用户（或游客）在卡片集合内的进度数量
     */
    public long countProgress(Long parsedUserId, List<Long> cardIds, Integer eqStatus, Integer geStatus) {
        return progressService.lambdaQuery()
                .eq(parsedUserId != null, BizUserProgress::getUserId, parsedUserId)
                .isNull(parsedUserId == null, BizUserProgress::getUserId)
                .in(BizUserProgress::getCardId, cardIds)
                .eq(eqStatus != null, BizUserProgress::getStatus, eqStatus)
                .ge(geStatus != null, BizUserProgress::getStatus, geStatus)
                .count();
    }

    /**
     * 批量构建科目名称映射
     */
    public Map<Long, String> buildSubjectNameMap(Set<Long> subjectIds) {
        if (subjectIds == null || subjectIds.isEmpty()) {
            return new HashMap<Long, String>();
        }
        List<BizSubject> subjects = subjectService.listByIds(subjectIds);
        return subjects.stream()
                .collect(Collectors.toMap(BizSubject::getSubjectId, BizSubject::getSubjectName));
    }

    /**
     * 批量构建用户昵称映射
     */
    public Map<Long, String> buildNicknameMap(Set<Long> userIds) {
        Map<Long, String> nicknameMap = new HashMap<Long, String>();
        if (userIds == null || userIds.isEmpty()) {
            return nicknameMap;
        }
        List<SysUser> users = userService.listByIds(userIds);
        for (SysUser u : users) {
            nicknameMap.put(u.getUserId(), u.getNickname() != null ? u.getNickname() : u.getUsername());
        }
        return nicknameMap;
    }

    /**
     * 批量统计（用户+卡片）学习次数，避免逐条 count 造成 N+1
     */
    public Map<String, Integer> buildStudyCountMap(List<Long> cardIds) {
        Map<String, Integer> countMap = new HashMap<String, Integer>();
        if (cardIds == null || cardIds.isEmpty()) {
            return countMap;
        }
        List<BizStudyHistory> histories = studyHistoryService.lambdaQuery()
                .in(BizStudyHistory::getCardId, cardIds)
                .select(BizStudyHistory::getUserId, BizStudyHistory::getCardId)
                .list();
        for (BizStudyHistory history : histories) {
            String key = historyKey(history.getUserId(), history.getCardId());
            Integer current = countMap.get(key);
            countMap.put(key, current == null ? 1 : current + 1);
        }
        return countMap;
    }

    /**
     * 批量查询（用户+卡片）最近一条学习记录，避免逐条查询造成 N+1
     */
    public Map<String, BizStudyHistory> buildLastRecordMap(List<Long> cardIds) {
        Map<String, BizStudyHistory> lastRecordMap = new HashMap<String, BizStudyHistory>();
        if (cardIds == null || cardIds.isEmpty()) {
            return lastRecordMap;
        }
        List<BizStudyHistory> histories = studyHistoryService.lambdaQuery()
                .in(BizStudyHistory::getCardId, cardIds)
                .orderByDesc(BizStudyHistory::getCreateTime)
                .list();
        for (BizStudyHistory history : histories) {
            String key = historyKey(history.getUserId(), history.getCardId());
            if (!lastRecordMap.containsKey(key)) {
                lastRecordMap.put(key, history);
            }
        }
        return lastRecordMap;
    }

    /**
     * 构建（用户+卡片）组合键
     */
    public String historyKey(Long userId, Long cardId) {
        return userId + ":" + cardId;
    }
}
