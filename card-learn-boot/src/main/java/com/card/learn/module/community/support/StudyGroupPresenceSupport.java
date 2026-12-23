package com.card.learn.module.community.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.community.mapper.BizStudyGroupMemberMapper;
import com.card.learn.module.community.model.entity.BizStudyGroupMember;
import com.card.learn.module.community.model.vo.GroupCheerVO;
import com.card.learn.module.community.model.vo.GroupPresenceVO;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 研友自习室轻量实时伴学支持（v3.0，纯 Redis 7 TTL 键，零新增中间件）
 * <p>在线键 TTL 90 分钟；加油防刷 1 小时内同对同目标仅计 1 次；Redis 不可用时优雅降级返回空列表。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StudyGroupPresenceSupport {

    private static final String PREFIX = "study:group:";
    private static final String PRESENCE_SEGMENT = ":presence:";
    private static final String CHEER_ANTI_SEGMENT = ":cheer:";
    private static final String CHEER_COUNT_SEGMENT = ":cheer:count:";
    private static final long PRESENCE_TTL_MINUTES = 90L;
    private static final long CHEER_ANTI_TTL_HOURS = 1L;
    private static final long CHEER_COUNT_TTL_HOURS = 24L;
    private static final String STATUS_FOCUSING = "FOCUSING";

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final ISysUserService sysUserService;
    private final BizStudyGroupMemberMapper memberMapper;

    /** 用户开始专注番茄钟时写入/续期在线键 */
    public void onFocusStart(Long userId, BizFocusSession session) {
        if (userId == null || session == null || session.getGroupId() == null) {
            return;
        }
        try {
            PresenceRecord record = new PresenceRecord();
            record.setUserId(userId);
            record.setSubjectId(session.getSubjectId());
            record.setPlannedMinutes(session.getPlannedMinutes() == null ? 25 : session.getPlannedMinutes());
            record.setStartedAt(System.currentTimeMillis());
            stringRedisTemplate.opsForValue().set(
                    presenceKey(session.getGroupId(), userId),
                    objectMapper.writeValueAsString(record),
                    PRESENCE_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("写入自习室在线状态失败: {}", e.getClass().getSimpleName());
        }
    }

    /** 用户结束专注番茄钟时清除在线键 */
    public void onFocusFinish(Long userId, BizFocusSession session) {
        if (userId == null || session == null || session.getGroupId() == null) {
            return;
        }
        try {
            stringRedisTemplate.delete(presenceKey(session.getGroupId(), userId));
        } catch (Exception e) {
            log.warn("清除自习室在线状态失败: {}", e.getClass().getSimpleName());
        }
    }

    /** 查询小组实时专注成员列表（仅暴露昵称/头像/专注状态/剩余分钟数） */
    public GroupPresenceVO listPresence(Long viewerUserId, Long groupId) {
        requireMember(viewerUserId, groupId);
        GroupPresenceVO vo = new GroupPresenceVO();
        vo.setGroupId(groupId);
        vo.setMembers(new ArrayList<GroupPresenceVO.FocusMemberVO>());
        try {
            Set<String> keys = stringRedisTemplate.keys(PREFIX + groupId + PRESENCE_SEGMENT + "*");
            if (keys == null || keys.isEmpty()) {
                return vo;
            }
            long now = System.currentTimeMillis();
            for (String key : keys) {
                String raw = stringRedisTemplate.opsForValue().get(key);
                if (raw == null || raw.trim().isEmpty()) {
                    continue;
                }
                PresenceRecord record = objectMapper.readValue(raw, PresenceRecord.class);
                if (record == null || record.getUserId() == null) {
                    continue;
                }
                GroupPresenceVO.FocusMemberVO member = toMemberVO(record, now, groupId);
                vo.getMembers().add(member);
            }
            Collections.sort(vo.getMembers(), new Comparator<GroupPresenceVO.FocusMemberVO>() {
                @Override
                public int compare(GroupPresenceVO.FocusMemberVO a, GroupPresenceVO.FocusMemberVO b) {
                    return Integer.compare(b.getCheerCount(), a.getCheerCount());
                }
            });
            vo.setFocusingCount(vo.getMembers().size());
        } catch (Exception e) {
            log.warn("查询自习室在线状态失败，优雅降级为空列表: {}", e.getClass().getSimpleName());
            vo.setMembers(new ArrayList<GroupPresenceVO.FocusMemberVO>());
            vo.setFocusingCount(0);
        }
        return vo;
    }

    /** 给正在专注的研友送出加油鼓励（1 小时内同对同目标仅计 1 次） */
    public GroupCheerVO cheer(Long actorUserId, Long groupId, Long targetUserId) {
        requireMember(actorUserId, groupId);
        if (targetUserId == null || targetUserId.longValue() == actorUserId.longValue()) {
            throw new BusinessException("加油目标无效");
        }
        requireMember(targetUserId, groupId);
        GroupCheerVO vo = new GroupCheerVO();
        vo.setGroupId(groupId);
        vo.setTargetUserId(targetUserId);
        try {
            String presence = stringRedisTemplate.opsForValue().get(presenceKey(groupId, targetUserId));
            if (presence == null || presence.trim().isEmpty()) {
                vo.setCounted(false);
                vo.setCheerCount(0);
                vo.setMessage("该研友当前未在专注中");
                return vo;
            }
            Boolean first = stringRedisTemplate.opsForValue().setIfAbsent(
                    cheerAntiKey(groupId, actorUserId, targetUserId), "1",
                    CHEER_ANTI_TTL_HOURS, TimeUnit.HOURS);
            String countKey = cheerCountKey(groupId, targetUserId);
            Long count = stringRedisTemplate.opsForValue().increment(countKey);
            if (count != null && count == 1L) {
                stringRedisTemplate.expire(countKey, CHEER_COUNT_TTL_HOURS, TimeUnit.HOURS);
            }
            vo.setCheerCount(count == null ? 0 : count.intValue());
            vo.setCounted(Boolean.TRUE.equals(first));
            vo.setMessage(Boolean.TRUE.equals(first) ? "加油已送达" : "1 小时内已为该研友加油过");
            return vo;
        } catch (Exception e) {
            log.warn("送出加油鼓励失败，优雅降级: {}", e.getClass().getSimpleName());
            vo.setCounted(false);
            vo.setCheerCount(0);
            vo.setMessage("实时服务暂不可用，请稍后再试");
            return vo;
        }
    }

    private GroupPresenceVO.FocusMemberVO toMemberVO(PresenceRecord record, long now, Long groupId) {
        SysUser user = sysUserService.getById(record.getUserId());
        GroupPresenceVO.FocusMemberVO member = new GroupPresenceVO.FocusMemberVO();
        member.setUserId(record.getUserId());
        member.setNickname(user == null || user.getNickname() == null ? "研友" : user.getNickname());
        member.setAvatar(user == null ? null : user.getAvatar());
        member.setSubjectId(record.getSubjectId());
        member.setStatus(STATUS_FOCUSING);
        int planned = record.getPlannedMinutes() == null ? 25 : Math.max(1, record.getPlannedMinutes());
        member.setPlannedMinutes(planned);
        long elapsedMinutes = record.getStartedAt() == null ? 0 : Math.max(0L, (now - record.getStartedAt()) / 60000L);
        member.setRemainingMinutes((int) Math.max(0L, planned - elapsedMinutes));
        try {
            String count = stringRedisTemplate.opsForValue().get(cheerCountKey(groupId, record.getUserId()));
            member.setCheerCount(count == null ? 0 : Math.max(0, Integer.parseInt(count)));
        } catch (Exception ignored) {
            member.setCheerCount(0);
        }
        return member;
    }

    private void requireMember(Long userId, Long groupId) {
        if (userId == null || groupId == null) {
            throw new BusinessException("请先登录并选择小组");
        }
        Long count = memberMapper.selectCount(new LambdaQueryWrapper<BizStudyGroupMember>()
                .eq(BizStudyGroupMember::getGroupId, groupId)
                .eq(BizStudyGroupMember::getUserId, userId));
        if (count == null || count == 0L) {
            throw new BusinessException("请先加入该小组");
        }
    }

    private String presenceKey(Long groupId, Long userId) {
        return PREFIX + groupId + PRESENCE_SEGMENT + userId;
    }

    private String cheerAntiKey(Long groupId, Long actorUserId, Long targetUserId) {
        return PREFIX + groupId + CHEER_ANTI_SEGMENT + actorUserId + ":" + targetUserId;
    }

    private String cheerCountKey(Long groupId, Long targetUserId) {
        return PREFIX + groupId + CHEER_COUNT_SEGMENT + targetUserId;
    }

    @Data
    public static class PresenceRecord {
        private Long userId;
        private Long subjectId;
        private Integer plannedMinutes;
        private Long startedAt;
    }
}
