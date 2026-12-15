package com.card.learn.module.learning.service.impl;

import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.LearningProfileVO;
import com.card.learn.module.system.model.dto.SprintConfigDTO;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * 智能复习画像支撑组件：默认画像懒初始化、每日上限解析、冲刺倒计时读取与 VO 转换。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmartReviewProfileSupport {

    private static final String KEY_DEFAULT_DAILY_CAP = "smart_review.default_daily_cap";

    private static final int DEFAULT_DAILY_CAP = 30;
    private static final int CAP_MIN = 10;
    private static final int CAP_MAX = 200;

    private static final int DEFAULT_ACTIVE_HOUR_START = 20;
    private static final int DEFAULT_ACTIVE_HOUR_END = 22;
    private static final int DEFAULT_REMINDER_HOUR = 20;
    private static final int DEFAULT_QUIET_HOUR_START = 23;
    private static final int DEFAULT_QUIET_HOUR_END = 7;
    private static final int SWITCH_ON = 1;
    private static final int SWITCH_OFF = 0;

    private final BizUserLearningProfileMapper profileMapper;

    private final ISysConfigService sysConfigService;

    /**
     * 获取用户画像，不存在时懒初始化默认画像（唯一键冲突时回查）
     */
    public BizUserLearningProfile getOrInitProfile(Long userId) {
        BizUserLearningProfile profile = profileMapper.selectByUserId(userId);
        if (profile != null) {
            return profile;
        }
        BizUserLearningProfile created = buildDefaultProfile(userId);
        try {
            profileMapper.insert(created);
            return created;
        } catch (DuplicateKeyException e) {
            log.debug("用户画像并发创建，回查已有画像 userId={}", userId);
            BizUserLearningProfile existing = profileMapper.selectByUserId(userId);
            return existing != null ? existing : created;
        }
    }

    /**
     * 解析用户每日复习上限：画像配置优先，缺省回退 sys_config 默认上限
     */
    public int resolveDailyCap(BizUserLearningProfile profile) {
        if (profile != null && profile.getDailyReviewCap() != null) {
            int cap = profile.getDailyReviewCap().intValue();
            if (cap >= CAP_MIN) {
                return Math.min(cap, CAP_MAX);
            }
        }
        return readDefaultDailyCap();
    }

    /**
     * 读取 sys_config 默认每日复习上限（非法或缺失时回退 30）
     */
    public int readDefaultDailyCap() {
        String raw = sysConfigService.getConfigValue(KEY_DEFAULT_DAILY_CAP);
        if (raw != null) {
            try {
                int value = Integer.parseInt(raw.trim());
                if (value >= CAP_MIN && value <= CAP_MAX) {
                    return value;
                }
            } catch (NumberFormatException e) {
                log.warn("sys_config {} 配置值非法: {}", KEY_DEFAULT_DAILY_CAP, raw);
            }
        }
        return DEFAULT_DAILY_CAP;
    }

    /**
     * 解析距考试天数：冲刺未启用/未配置/已过期时返回 null（按未配置处理）
     */
    public Integer resolveDaysToExam() {
        SprintConfigDTO sprint = sysConfigService.getSprintConfig();
        if (sprint == null || !Boolean.TRUE.equals(sprint.getEnabled())
                || Boolean.TRUE.equals(sprint.getIsExpired()) || sprint.getDaysRemaining() == null) {
            return null;
        }
        long days = sprint.getDaysRemaining().longValue();
        if (days < 0L) {
            return null;
        }
        return Integer.valueOf((int) Math.min(days, Integer.MAX_VALUE));
    }

    /**
     * 实体转 VO
     */
    public LearningProfileVO toVO(BizUserLearningProfile profile) {
        LearningProfileVO vo = new LearningProfileVO();
        if (profile == null) {
            return vo;
        }
        vo.setUserId(profile.getUserId());
        vo.setActiveHourStart(profile.getActiveHourStart());
        vo.setActiveHourEnd(profile.getActiveHourEnd());
        vo.setDailyReviewCap(profile.getDailyReviewCap());
        vo.setReminderEnabled(profile.getReminderEnabled());
        vo.setReminderHour(profile.getReminderHour());
        vo.setQuietHourStart(profile.getQuietHourStart());
        vo.setQuietHourEnd(profile.getQuietHourEnd());
        vo.setEmailReminderEnabled(profile.getEmailReminderEnabled());
        vo.setPushReminderEnabled(profile.getPushReminderEnabled());
        vo.setLastProfiledTime(profile.getLastProfiledTime());
        return vo;
    }

    private BizUserLearningProfile buildDefaultProfile(Long userId) {
        BizUserLearningProfile profile = new BizUserLearningProfile();
        profile.setUserId(userId);
        profile.setActiveHourStart(Integer.valueOf(DEFAULT_ACTIVE_HOUR_START));
        profile.setActiveHourEnd(Integer.valueOf(DEFAULT_ACTIVE_HOUR_END));
        profile.setDailyReviewCap(Integer.valueOf(readDefaultDailyCap()));
        profile.setReminderEnabled(Integer.valueOf(SWITCH_ON));
        profile.setReminderHour(Integer.valueOf(DEFAULT_REMINDER_HOUR));
        profile.setQuietHourStart(Integer.valueOf(DEFAULT_QUIET_HOUR_START));
        profile.setQuietHourEnd(Integer.valueOf(DEFAULT_QUIET_HOUR_END));
        profile.setEmailReminderEnabled(Integer.valueOf(SWITCH_OFF));
        profile.setPushReminderEnabled(Integer.valueOf(SWITCH_ON));
        return profile;
    }
}
