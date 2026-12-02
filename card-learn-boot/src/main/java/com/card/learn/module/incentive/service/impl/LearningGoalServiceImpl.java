package com.card.learn.module.incentive.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.module.incentive.model.entity.BizGoalRecord;
import com.card.learn.module.incentive.model.entity.BizLearningGoal;
import com.card.learn.module.incentive.model.entity.BizUserDailyCount;
import com.card.learn.module.incentive.mapper.BizGoalRecordMapper;
import com.card.learn.module.incentive.mapper.BizLearningGoalMapper;
import com.card.learn.module.incentive.mapper.BizUserDailyCountMapper;
import com.card.learn.module.incentive.service.LearningGoalService;
import com.card.learn.module.incentive.model.dto.GoalSetDTO;
import com.card.learn.module.incentive.model.vo.GoalProgressVO;
import com.card.learn.module.incentive.model.vo.LearningGoalVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/**
 * 学习目标Service实现
 */
@Service
@RequiredArgsConstructor
public class LearningGoalServiceImpl implements LearningGoalService {

    /** 目标启用标记：1=启用 */
    private static final int GOAL_ENABLED = 1;

    /** 目标未完成标记 */
    private static final int GOAL_NOT_COMPLETED = 0;

    /** 目标已完成标记 */
    private static final int GOAL_COMPLETED = 1;

    /** 百分比精度：保留 1 位小数 */
    private static final double PERCENT_SCALE = 10.0;

    /** 百分比上限 */
    private static final double PERCENT_MAX = 100.0;

    /** 一天偏移量 */
    private static final int ONE_DAY = 1;

    private final BizLearningGoalMapper learningGoalMapper;

    private final BizGoalRecordMapper goalRecordMapper;

    private final BizUserDailyCountMapper dailyCountMapper;

    @Override
    public LearningGoalVO getCurrentGoal(Long userId) {
        LambdaQueryWrapper<BizLearningGoal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizLearningGoal::getUserId, userId);
        List<BizLearningGoal> goals = learningGoalMapper.selectList(wrapper);
        if (goals == null) {
            goals = new ArrayList<>();
        }

        LearningGoalVO vo = new LearningGoalVO();
        vo.setDailyLearnTarget(AppConstants.DEFAULT_DAILY_LEARN_TARGET);
        vo.setDailyMasterTarget(AppConstants.DEFAULT_DAILY_MASTER_TARGET);
        vo.setEnabled(true);

        for (BizLearningGoal goal : goals) {
            if (AppConstants.GOAL_TYPE_DAILY_LEARN.equals(goal.getGoalType())) {
                vo.setDailyLearnTarget(goal.getTargetCount());
                vo.setEnabled(goal.getEnabled() != null && goal.getEnabled() == GOAL_ENABLED);
                vo.setReminderHour(goal.getReminderHour());
                vo.setReminderMinute(goal.getReminderMinute());
            } else if (AppConstants.GOAL_TYPE_DAILY_MASTER.equals(goal.getGoalType())) {
                vo.setDailyMasterTarget(goal.getTargetCount());
            }
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LearningGoalVO setGoal(Long userId, GoalSetDTO dto) {
        LocalDate today = LocalDate.now();
        if (dto.getDailyLearnTarget() != null) {
            saveOrUpdateGoal(userId, AppConstants.GOAL_TYPE_DAILY_LEARN, dto.getDailyLearnTarget(),
                    dto.getEnabled(), dto.getReminderHour(), dto.getReminderMinute());
            saveOrUpdateGoalRecord(userId, today, AppConstants.GOAL_TYPE_DAILY_LEARN, dto.getDailyLearnTarget());
        }
        if (dto.getDailyMasterTarget() != null) {
            saveOrUpdateGoal(userId, AppConstants.GOAL_TYPE_DAILY_MASTER, dto.getDailyMasterTarget(),
                    dto.getEnabled(), dto.getReminderHour(), dto.getReminderMinute());
            saveOrUpdateGoalRecord(userId, today, AppConstants.GOAL_TYPE_DAILY_MASTER, dto.getDailyMasterTarget());
        }
        return getCurrentGoal(userId);
    }

    @Override
    public GoalProgressVO getGoalProgress(Long userId) {
        LocalDate today = LocalDate.now();
        LearningGoalVO goal = getCurrentGoal(userId);
        BizUserDailyCount count = dailyCountMapper.selectByUserAndDate(userId, today);

        int learnTarget = valueOrZero(goal.getDailyLearnTarget());
        int masterTarget = valueOrZero(goal.getDailyMasterTarget());
        int learnProgress = count != null && count.getLearnCount() != null ? count.getLearnCount() : 0;
        int masterProgress = count != null && count.getMasterCount() != null ? count.getMasterCount() : 0;

        GoalProgressVO vo = new GoalProgressVO();
        vo.setDate(today.toString());
        vo.setLearnTarget(learnTarget);
        vo.setMasterTarget(masterTarget);
        vo.setLearnProgress(learnProgress);
        vo.setMasterProgress(masterProgress);
        vo.setLearnCompleted(learnProgress >= learnTarget);
        vo.setMasterCompleted(masterProgress >= masterTarget);
        vo.setLearnPercent(percent(learnProgress, learnTarget));
        vo.setMasterPercent(percent(masterProgress, masterTarget));
        return vo;
    }

    @Override
    public List<GoalProgressVO> getWeekGoalProgress(Long userId) {
        LocalDate today = LocalDate.now();
        LocalDate startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        List<GoalProgressVO> records = goalRecordMapper.selectWeekRecords(userId, startOfWeek, today);
        if (records == null) {
            return new ArrayList<>();
        }
        LearningGoalVO goal = getCurrentGoal(userId);
        int learnTarget = valueOrZero(goal.getDailyLearnTarget());
        int masterTarget = valueOrZero(goal.getDailyMasterTarget());

        for (GoalProgressVO record : records) {
            record.setLearnTarget(learnTarget);
            record.setMasterTarget(masterTarget);
            record.setLearnPercent(percent(
                    record.getLearnProgress() != null ? record.getLearnProgress() : 0, learnTarget));
            record.setMasterPercent(percent(
                    record.getMasterProgress() != null ? record.getMasterProgress() : 0, masterTarget));
        }
        return records;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateGoalProgress(Long userId, String sourceType) {
        String goalType = resolveGoalType(sourceType);
        if (goalType == null) {
            return;
        }

        LocalDate today = LocalDate.now();
        List<BizGoalRecord> records = goalRecordMapper.selectByUserAndDate(userId, today);
        if (records != null) {
            for (BizGoalRecord record : records) {
                if (goalType.equals(record.getGoalType())) {
                    int actual = (record.getActualCount() != null ? record.getActualCount() : 0) + ONE_DAY;
                    record.setActualCount(actual);
                    int target = record.getTargetCount() != null ? record.getTargetCount() : 0;
                    if (actual >= target) {
                        record.setCompleted(GOAL_COMPLETED);
                    }
                    goalRecordMapper.updateById(record);
                    return;
                }
            }
        }

        // 不存在则创建
        LearningGoalVO goal = getCurrentGoal(userId);
        int target = AppConstants.GOAL_TYPE_DAILY_LEARN.equals(goalType)
                ? valueOrZero(goal.getDailyLearnTarget())
                : valueOrZero(goal.getDailyMasterTarget());
        BizGoalRecord newRecord = new BizGoalRecord();
        newRecord.setUserId(userId);
        newRecord.setGoalDate(today);
        newRecord.setGoalType(goalType);
        newRecord.setTargetCount(target);
        newRecord.setActualCount(1);
        // 目标值 <= 1 时，首次记录即达成
        newRecord.setCompleted(ONE_DAY >= target ? GOAL_COMPLETED : GOAL_NOT_COMPLETED);
        goalRecordMapper.insert(newRecord);
    }

    private String resolveGoalType(String sourceType) {
        if (AppConstants.EXP_SOURCE_STUDY.equals(sourceType)) {
            return AppConstants.GOAL_TYPE_DAILY_LEARN;
        }
        if (AppConstants.EXP_SOURCE_MASTER.equals(sourceType)) {
            return AppConstants.GOAL_TYPE_DAILY_MASTER;
        }
        return null;
    }

    private int valueOrZero(Integer value) {
        return value != null ? value : 0;
    }

    private Double percent(int progress, int target) {
        if (target <= 0) {
            return 0.0;
        }
        return Math.min(PERCENT_MAX, Math.round(progress * 1000.0 / target) / PERCENT_SCALE);
    }

    private void saveOrUpdateGoal(Long userId, String goalType, Integer targetCount,
                                  Boolean enabled, Integer reminderHour, Integer reminderMinute) {
        LambdaQueryWrapper<BizLearningGoal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizLearningGoal::getUserId, userId)
                .eq(BizLearningGoal::getGoalType, goalType);
        BizLearningGoal existing = learningGoalMapper.selectOne(wrapper);

        if (existing != null) {
            if (targetCount != null) {
                existing.setTargetCount(targetCount);
            }
            if (enabled != null) {
                existing.setEnabled(enabled ? GOAL_ENABLED : 0);
            }
            if (reminderHour != null) {
                existing.setReminderHour(reminderHour);
            }
            if (reminderMinute != null) {
                existing.setReminderMinute(reminderMinute);
            }
            learningGoalMapper.updateById(existing);
            return;
        }

        BizLearningGoal goal = new BizLearningGoal();
        goal.setUserId(userId);
        goal.setGoalType(goalType);
        goal.setTargetCount(targetCount != null ? targetCount : AppConstants.DEFAULT_DAILY_LEARN_TARGET);
        goal.setEnabled(enabled != null && enabled ? GOAL_ENABLED : 0);
        goal.setReminderHour(reminderHour);
        goal.setReminderMinute(reminderMinute);
        learningGoalMapper.insert(goal);
    }

    private void saveOrUpdateGoalRecord(Long userId, LocalDate date, String goalType, int targetCount) {
        LambdaQueryWrapper<BizGoalRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizGoalRecord::getUserId, userId)
                .eq(BizGoalRecord::getGoalDate, date)
                .eq(BizGoalRecord::getGoalType, goalType);
        BizGoalRecord existing = goalRecordMapper.selectOne(wrapper);

        if (existing != null) {
            existing.setTargetCount(targetCount);
            int actual = existing.getActualCount() != null ? existing.getActualCount() : 0;
            existing.setCompleted(actual >= targetCount ? GOAL_COMPLETED : GOAL_NOT_COMPLETED);
            goalRecordMapper.updateById(existing);
            return;
        }

        BizGoalRecord record = new BizGoalRecord();
        record.setUserId(userId);
        record.setGoalDate(date);
        record.setGoalType(goalType);
        record.setTargetCount(targetCount);
        record.setActualCount(0);
        record.setCompleted(GOAL_NOT_COMPLETED);
        goalRecordMapper.insert(record);
    }
}
