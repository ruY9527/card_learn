package com.card.learn.module.community.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.StudyGroupRole;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.community.group.GroupCheckinRanker;
import com.card.learn.module.community.mapper.BizStudyGroupCheckinMapper;
import com.card.learn.module.community.mapper.BizStudyGroupMapper;
import com.card.learn.module.community.mapper.BizStudyGroupMemberMapper;
import com.card.learn.module.community.model.dto.StudyGroupCheckinDTO;
import com.card.learn.module.community.model.dto.StudyGroupCreateDTO;
import com.card.learn.module.community.model.entity.BizStudyGroup;
import com.card.learn.module.community.model.entity.BizStudyGroupCheckin;
import com.card.learn.module.community.model.entity.BizStudyGroupMember;
import com.card.learn.module.community.model.vo.GroupRankingVO;
import com.card.learn.module.community.model.vo.StudyGroupVO;
import com.card.learn.module.community.service.IStudyGroupService;
import com.card.learn.module.learning.support.ShareCodeGenerator;
import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 研友小组 / 自习室服务实现（v2.1）
 */
@Service
@RequiredArgsConstructor
public class StudyGroupServiceImpl implements IStudyGroupService {

    private final BizStudyGroupMapper groupMapper;
    private final BizStudyGroupMemberMapper memberMapper;
    private final BizStudyGroupCheckinMapper checkinMapper;

    private ILearnPlatformConfigService platformConfigService;

    @Autowired(required = false)
    public void setPlatformConfigService(ILearnPlatformConfigService platformConfigService) {
        this.platformConfigService = platformConfigService;
    }

    @Override
    public List<StudyGroupVO> listGroups(Long userId, Long subjectId, boolean mineOnly) {
        Set<Long> myGroupIds = new HashSet<Long>();
        if (userId != null) {
            List<BizStudyGroupMember> memberships = memberMapper.selectList(
                    new LambdaQueryWrapper<BizStudyGroupMember>().eq(BizStudyGroupMember::getUserId, userId));
            for (BizStudyGroupMember m : memberships) {
                myGroupIds.add(m.getGroupId());
            }
        }
        if (mineOnly && myGroupIds.isEmpty()) {
            return new ArrayList<StudyGroupVO>();
        }
        LambdaQueryWrapper<BizStudyGroup> qw = new LambdaQueryWrapper<BizStudyGroup>();
        if (mineOnly) {
            qw.in(BizStudyGroup::getGroupId, myGroupIds);
        } else {
            qw.eq(BizStudyGroup::getIsPublic, 1);
        }
        if (subjectId != null) {
            qw.eq(BizStudyGroup::getSubjectId, subjectId);
        }
        qw.orderByDesc(BizStudyGroup::getMemberCount).orderByDesc(BizStudyGroup::getCreateTime);
        List<BizStudyGroup> groups = groupMapper.selectList(qw);
        List<StudyGroupVO> result = new ArrayList<StudyGroupVO>(groups.size());
        for (BizStudyGroup g : groups) {
            result.add(toVO(g, myGroupIds.contains(g.getGroupId())));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StudyGroupVO createGroup(Long userId, StudyGroupCreateDTO dto) {
        requireUser(userId);
        LearnPlatformConfigDTO.CommunityRule communityRule = (platformConfigService != null
                && platformConfigService.getConfig() != null)
                ? platformConfigService.getConfig().getCommunity() : null;
        if (communityRule != null && !communityRule.isAllowCreateGroup()) {
            throw new BusinessException("管理员暂未开放新建研友自习室功能");
        }
        if (dto == null || dto.getGroupName() == null || dto.getGroupName().trim().isEmpty()) {
            throw new BusinessException("小组名称不能为空");
        }
        int defaultMaxMembers = communityRule != null ? communityRule.getDefaultGroupMaxMembers() : 50;
        BizStudyGroup group = new BizStudyGroup();
        group.setGroupName(dto.getGroupName().trim());
        group.setDescription(dto.getDescription());
        group.setSubjectId(dto.getSubjectId());
        group.setInviteCode(ShareCodeGenerator.generate());
        group.setOwnerId(userId);
        group.setMaxMembers(dto.getMaxMembers() == null ? defaultMaxMembers : Math.max(2, Math.min(200, dto.getMaxMembers())));
        group.setMemberCount(1);
        group.setDailyTargetCards(dto.getDailyTargetCards() == null ? 20 : Math.max(5, Math.min(200, dto.getDailyTargetCards())));
        group.setIsPublic(dto.getIsPublic() == null ? 1 : (dto.getIsPublic() == 0 ? 0 : 1));
        group.setCreateTime(LocalDateTime.now());
        groupMapper.insert(group);

        BizStudyGroupMember owner = new BizStudyGroupMember();
        owner.setGroupId(group.getGroupId());
        owner.setUserId(userId);
        owner.setRole(StudyGroupRole.OWNER.getCode());
        owner.setJoinedAt(LocalDateTime.now());
        memberMapper.insert(owner);
        return toVO(group, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StudyGroupVO joinGroup(Long userId, Long groupId, String inviteCode) {
        requireUser(userId);
        BizStudyGroup group = null;
        if (inviteCode != null && !inviteCode.trim().isEmpty()) {
            group = groupMapper.selectOne(new LambdaQueryWrapper<BizStudyGroup>()
                    .eq(BizStudyGroup::getInviteCode, inviteCode.trim().toUpperCase()));
        } else if (groupId != null) {
            group = groupMapper.selectById(groupId);
            if (group != null && !Integer.valueOf(1).equals(group.getIsPublic())) {
                throw new BusinessException("私密小组请使用邀请码加入");
            }
        }
        if (group == null) {
            throw new BusinessException("小组不存在或邀请码无效");
        }
        BizStudyGroupMember existing = findMember(group.getGroupId(), userId);
        if (existing != null) {
            return toVO(group, true);
        }
        int cur = group.getMemberCount() == null ? 0 : group.getMemberCount();
        int max = group.getMaxMembers() == null ? 50 : group.getMaxMembers();
        if (cur >= max) {
            throw new BusinessException("小组人数已满");
        }
        BizStudyGroupMember member = new BizStudyGroupMember();
        member.setGroupId(group.getGroupId());
        member.setUserId(userId);
        member.setRole(StudyGroupRole.MEMBER.getCode());
        member.setJoinedAt(LocalDateTime.now());
        memberMapper.insert(member);

        group.setMemberCount(cur + 1);
        groupMapper.updateById(group);
        return toVO(group, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void leaveGroup(Long userId, Long groupId) {
        requireUser(userId);
        BizStudyGroup group = groupMapper.selectById(groupId);
        if (group == null) {
            throw new BusinessException("小组不存在");
        }
        BizStudyGroupMember member = findMember(groupId, userId);
        if (member == null) {
            return;
        }
        memberMapper.deleteById(member.getId());
        int cur = group.getMemberCount() == null ? 1 : group.getMemberCount();
        group.setMemberCount(Math.max(0, cur - 1));
        groupMapper.updateById(group);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> checkin(Long userId, Long groupId, StudyGroupCheckinDTO dto) {
        requireUser(userId);
        if (findMember(groupId, userId) == null) {
            throw new BusinessException("请先加入该小组再打卡");
        }
        LocalDate today = LocalDate.now();
        int cards = dto == null || dto.getStudiedCards() == null ? 0 : Math.max(0, dto.getStudiedCards());
        String note = dto == null ? null : dto.getNote();
        BizStudyGroupCheckin existing = checkinMapper.selectOne(
                new LambdaQueryWrapper<BizStudyGroupCheckin>()
                        .eq(BizStudyGroupCheckin::getGroupId, groupId)
                        .eq(BizStudyGroupCheckin::getUserId, userId)
                        .eq(BizStudyGroupCheckin::getCheckinDate, today));
        boolean created;
        if (existing == null) {
            BizStudyGroupCheckin c = new BizStudyGroupCheckin();
            c.setGroupId(groupId);
            c.setUserId(userId);
            c.setCheckinDate(today);
            c.setStudiedCards(cards);
            c.setNote(note);
            c.setCreateTime(LocalDateTime.now());
            checkinMapper.insert(c);
            created = true;
        } else {
            existing.setStudiedCards(Math.max(existing.getStudiedCards() == null ? 0 : existing.getStudiedCards(), cards));
            if (note != null && !note.trim().isEmpty()) {
                existing.setNote(note.trim());
            }
            checkinMapper.updateById(existing);
            created = false;
        }
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("checkedIn", true);
        resp.put("firstTimeToday", created);
        resp.put("checkinDate", today.toString());
        return resp;
    }

    @Override
    public GroupRankingVO getWeeklyRanking(Long userId, Long groupId) {
        BizStudyGroup group = groupMapper.selectById(groupId);
        if (group == null) {
            throw new BusinessException("小组不存在");
        }
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(6);
        List<BizStudyGroupCheckin> recent = checkinMapper.selectList(
                new LambdaQueryWrapper<BizStudyGroupCheckin>()
                        .eq(BizStudyGroupCheckin::getGroupId, groupId)
                        .ge(BizStudyGroupCheckin::getCheckinDate, start));
        return GroupCheckinRanker.rank(groupId, group.getMemberCount() == null ? 0 : group.getMemberCount(), today, recent);
    }

    private BizStudyGroupMember findMember(Long groupId, Long userId) {
        return memberMapper.selectOne(new LambdaQueryWrapper<BizStudyGroupMember>()
                .eq(BizStudyGroupMember::getGroupId, groupId)
                .eq(BizStudyGroupMember::getUserId, userId));
    }

    private StudyGroupVO toVO(BizStudyGroup g, boolean joined) {
        StudyGroupVO vo = new StudyGroupVO();
        vo.setGroupId(g.getGroupId());
        vo.setGroupName(g.getGroupName());
        vo.setDescription(g.getDescription());
        vo.setSubjectId(g.getSubjectId());
        vo.setInviteCode(g.getInviteCode());
        vo.setOwnerId(g.getOwnerId());
        vo.setMaxMembers(g.getMaxMembers());
        vo.setMemberCount(g.getMemberCount());
        vo.setDailyTargetCards(g.getDailyTargetCards());
        vo.setIsPublic(g.getIsPublic());
        vo.setJoined(joined);
        vo.setCreateTime(g.getCreateTime());
        return vo;
    }

    private void requireUser(Long userId) {
        com.card.learn.common.util.Preconditions.requireUser(userId);
    }
}
