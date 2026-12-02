package com.card.learn.module.incentive.service.impl;

import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.util.LevelExpUtil;
import com.card.learn.module.incentive.model.entity.BizExpLog;
import com.card.learn.module.incentive.model.entity.BizUserLevel;
import com.card.learn.module.incentive.mapper.BizExpLogMapper;
import com.card.learn.module.incentive.mapper.BizUserLevelMapper;
import com.card.learn.module.incentive.service.DailyCountService;
import com.card.learn.module.incentive.service.ExpLevelService;
import com.card.learn.module.incentive.service.LearningGoalService;
import com.card.learn.module.incentive.model.vo.ExpLogVO;
import com.card.learn.module.incentive.model.vo.UserLevelVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 经验值与等级Service实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExpLevelServiceImpl implements ExpLevelService {

    /** 新用户初始等级 */
    private static final int INITIAL_LEVEL = 1;

    /** 初始经验值 */
    private static final int INITIAL_EXP = 0;

    /** 经验值日志分页起点补偿 */
    private static final int ONE_DAY = 1;

    private final BizUserLevelMapper userLevelMapper;

    private final BizExpLogMapper expLogMapper;

    private final DailyCountService dailyCountService;

    private final LearningGoalService learningGoalService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void awardExp(Long userId, int exp, String sourceType, String sourceId, String description) {
        if (userId == null || exp <= 0) {
            return;
        }

        BizUserLevel userLevel = getOrCreateUserLevel(userId);
        int oldLevel = userLevel.getLevel() != null ? userLevel.getLevel() : INITIAL_LEVEL;
        int currentExp = userLevel.getCurrentExp() != null ? userLevel.getCurrentExp() : INITIAL_EXP;
        int totalExp = userLevel.getTotalExp() != null ? userLevel.getTotalExp() : INITIAL_EXP;

        userLevel.setCurrentExp(currentExp + exp);
        userLevel.setTotalExp(totalExp + exp);

        int newLevel = LevelExpUtil.calculateLevel(userLevel.getTotalExp());
        if (newLevel > oldLevel) {
            userLevel.setLevel(newLevel);
            log.info("用户 {} 升级: {} -> {}", userId, oldLevel, newLevel);
        }
        userLevelMapper.updateById(userLevel);

        BizExpLog expLog = new BizExpLog();
        expLog.setUserId(userId);
        expLog.setExpChange(exp);
        expLog.setSourceType(sourceType);
        expLog.setSourceId(sourceId);
        expLog.setDescription(description);
        expLogMapper.insert(expLog);

        dailyCountService.updateDailyCount(userId, sourceType);
        learningGoalService.updateGoalProgress(userId, sourceType);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean awardExpOnce(Long userId, int exp, String sourceType, String sourceId, String description) {
        if (userId == null || exp <= 0) {
            return false;
        }
        // 同一用户、同一来源、同一来源ID当天只发放一次，防止重复提交刷经验
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(ONE_DAY);
        LambdaQueryWrapper<BizExpLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizExpLog::getUserId, userId)
                .eq(BizExpLog::getSourceType, sourceType)
                .eq(BizExpLog::getSourceId, sourceId)
                .ge(BizExpLog::getCreateTime, startOfDay)
                .lt(BizExpLog::getCreateTime, endOfDay);
        Long count = expLogMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            log.debug("用户 {} 当天已发放 {}/{} 经验，跳过", userId, sourceType, sourceId);
            return false;
        }
        awardExp(userId, exp, sourceType, sourceId, description);
        return true;
    }

    @Override
    public UserLevelVO getLevelInfo(Long userId) {
        BizUserLevel userLevel = getOrCreateUserLevel(userId);
        int level = userLevel.getLevel() != null ? userLevel.getLevel() : INITIAL_LEVEL;
        int totalExp = userLevel.getTotalExp() != null ? userLevel.getTotalExp() : INITIAL_EXP;

        UserLevelVO vo = new UserLevelVO();
        vo.setLevel(level);
        vo.setLevelName(resolveLevelName(level));
        vo.setCurrentExp(userLevel.getCurrentExp());
        vo.setTotalExp(totalExp);

        int maxLevel = LevelExpUtil.maxLevel();
        if (level < maxLevel) {
            int nextLevelExp = LevelExpUtil.expOfLevel(level + 1);
            vo.setNextLevelExp(nextLevelExp);
            vo.setProgressPercent(LevelExpUtil.calculateLevelProgressPercent(level, totalExp));
            vo.setExpToNextLevel(Math.max(0, nextLevelExp - totalExp));
        } else {
            vo.setNextLevelExp(LevelExpUtil.expOfLevel(maxLevel));
            vo.setProgressPercent(100.0);
            vo.setExpToNextLevel(0);
        }
        return vo;
    }

    @Override
    public Page<ExpLogVO> getExpLogPage(Long userId, String sourceType, int pageNum, int pageSize) {
        Page<ExpLogVO> page = new Page<>(pageNum, pageSize);
        return expLogMapper.selectExpLogPage(page, userId, sourceType);
    }

    @Override
    public BizUserLevel getOrCreateUserLevel(Long userId) {
        LambdaQueryWrapper<BizUserLevel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizUserLevel::getUserId, userId);
        BizUserLevel userLevel = userLevelMapper.selectOne(wrapper);
        if (userLevel == null) {
            userLevel = new BizUserLevel();
            userLevel.setUserId(userId);
            userLevel.setLevel(INITIAL_LEVEL);
            userLevel.setCurrentExp(INITIAL_EXP);
            userLevel.setTotalExp(INITIAL_EXP);
            userLevelMapper.insert(userLevel);
        }
        return userLevel;
    }

    private String resolveLevelName(int level) {
        String[] names = AppMessages.LEVEL_NAMES;
        if (level >= 0 && level < names.length) {
            return names[level];
        }
        return names[names.length - 1];
    }
}
