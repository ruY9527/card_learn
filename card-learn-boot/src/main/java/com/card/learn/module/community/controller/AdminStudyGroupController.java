package com.card.learn.module.community.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.module.community.mapper.BizStudyGroupCheckinMapper;
import com.card.learn.module.community.mapper.BizStudyGroupMapper;
import com.card.learn.module.community.mapper.BizStudyGroupMemberMapper;
import com.card.learn.module.community.model.entity.BizStudyGroup;
import com.card.learn.module.community.model.entity.BizStudyGroupCheckin;
import com.card.learn.module.community.model.entity.BizStudyGroupMember;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 研友自习室管理端治理控制器（v6.8，/admin/** 仅管理员可访问）
 */
@RestController
@RequestMapping("/admin/groups")
@Api(tags = "研友自习室治理（管理端）")
@RequiredArgsConstructor
public class AdminStudyGroupController {

    private final BizStudyGroupMapper groupMapper;
    private final BizStudyGroupMemberMapper memberMapper;
    private final BizStudyGroupCheckinMapper checkinMapper;
    private final ISysUserService sysUserService;

    @GetMapping
    @ApiOperation("查询全站研友自习室（含公开与私密）")
    public Result<List<Map<String, Object>>> listGroups(
            @RequestParam(value = "isPublic", required = false) Integer isPublic,
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "keyword", required = false) String keyword) {
        LambdaQueryWrapper<BizStudyGroup> qw = new LambdaQueryWrapper<BizStudyGroup>();
        if (isPublic != null) {
            qw.eq(BizStudyGroup::getIsPublic, isPublic == 1 ? 1 : 0);
        }
        if (subjectId != null) {
            qw.eq(BizStudyGroup::getSubjectId, subjectId);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.like(BizStudyGroup::getGroupName, keyword.trim());
        }
        qw.orderByDesc(BizStudyGroup::getMemberCount).orderByDesc(BizStudyGroup::getCreateTime);
        List<BizStudyGroup> groups = groupMapper.selectList(qw);
        LocalDate weekAgo = LocalDate.now().minusDays(6);
        Map<Long, String> userNameCache = new HashMap<Long, String>();
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>(groups.size());
        for (BizStudyGroup g : groups) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("groupId", g.getGroupId());
            row.put("groupName", g.getGroupName());
            row.put("description", g.getDescription());
            row.put("subjectId", g.getSubjectId());
            row.put("inviteCode", g.getInviteCode());
            row.put("ownerId", g.getOwnerId());
            row.put("ownerName", resolveUserName(g.getOwnerId(), userNameCache));
            row.put("maxMembers", g.getMaxMembers());
            row.put("memberCount", g.getMemberCount());
            row.put("dailyTargetCards", g.getDailyTargetCards());
            row.put("isPublic", g.getIsPublic());
            row.put("createTime", g.getCreateTime());
            Long weekCheckins = checkinMapper.selectCount(new LambdaQueryWrapper<BizStudyGroupCheckin>()
                    .eq(BizStudyGroupCheckin::getGroupId, g.getGroupId())
                    .ge(BizStudyGroupCheckin::getCheckinDate, weekAgo));
            row.put("weeklyCheckins", weekCheckins == null ? 0L : weekCheckins);
            result.add(row);
        }
        return Result.success(result);
    }

    @PutMapping("/{groupId}")
    @ApiOperation("管理员编辑自习室信息、上限与公开状态")
    public Result<BizStudyGroup> updateGroup(@PathVariable Long groupId, @RequestBody Map<String, Object> body) {
        BizStudyGroup group = groupMapper.selectById(groupId);
        if (group == null) {
            throw new BusinessException("自习室不存在");
        }
        if (body != null) {
            if (body.get("groupName") != null && !body.get("groupName").toString().trim().isEmpty()) {
                group.setGroupName(body.get("groupName").toString().trim());
            }
            if (body.get("description") != null) {
                group.setDescription(body.get("description").toString().trim());
            }
            if (body.get("maxMembers") != null) {
                int max = Integer.parseInt(body.get("maxMembers").toString());
                group.setMaxMembers(Math.max(2, Math.min(500, max)));
            }
            if (body.get("dailyTargetCards") != null) {
                int target = Integer.parseInt(body.get("dailyTargetCards").toString());
                group.setDailyTargetCards(Math.max(5, Math.min(300, target)));
            }
            if (body.get("isPublic") != null) {
                group.setIsPublic(Integer.parseInt(body.get("isPublic").toString()) == 1 ? 1 : 0);
            }
            if (body.containsKey("subjectId")) {
                Object sv = body.get("subjectId");
                group.setSubjectId(sv == null || sv.toString().trim().isEmpty() ? null : Long.valueOf(sv.toString()));
            }
            groupMapper.updateById(group);
        }
        return Result.success(group);
    }

    @GetMapping("/{groupId}/members")
    @ApiOperation("查看自习室成员列表")
    public Result<List<Map<String, Object>>> listMembers(@PathVariable Long groupId) {
        BizStudyGroup group = groupMapper.selectById(groupId);
        if (group == null) {
            throw new BusinessException("自习室不存在");
        }
        List<BizStudyGroupMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<BizStudyGroupMember>()
                        .eq(BizStudyGroupMember::getGroupId, groupId)
                        .orderByAsc(BizStudyGroupMember::getJoinedAt));
        Map<Long, String> cache = new HashMap<Long, String>();
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>(members.size());
        for (BizStudyGroupMember m : members) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("id", m.getId());
            row.put("userId", m.getUserId());
            row.put("nickname", resolveUserName(m.getUserId(), cache));
            row.put("role", m.getRole());
            row.put("joinedAt", m.getJoinedAt());
            result.add(row);
        }
        return Result.success(result);
    }

    @DeleteMapping("/{groupId}/members/{userId}")
    @ApiOperation("管理员移出指定成员")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> removeMember(@PathVariable Long groupId, @PathVariable Long userId) {
        BizStudyGroup group = groupMapper.selectById(groupId);
        if (group == null) {
            throw new BusinessException("自习室不存在");
        }
        int deleted = memberMapper.delete(new LambdaQueryWrapper<BizStudyGroupMember>()
                .eq(BizStudyGroupMember::getGroupId, groupId)
                .eq(BizStudyGroupMember::getUserId, userId));
        if (deleted > 0) {
            Long remain = memberMapper.selectCount(new LambdaQueryWrapper<BizStudyGroupMember>()
                    .eq(BizStudyGroupMember::getGroupId, groupId));
            group.setMemberCount(remain == null ? 0 : remain.intValue());
            groupMapper.updateById(group);
        }
        return Result.success();
    }

    @DeleteMapping("/{groupId}")
    @ApiOperation("管理员解散自习室")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> dissolveGroup(@PathVariable Long groupId) {
        BizStudyGroup group = groupMapper.selectById(groupId);
        if (group == null) {
            throw new BusinessException("自习室不存在");
        }
        checkinMapper.delete(new LambdaQueryWrapper<BizStudyGroupCheckin>()
                .eq(BizStudyGroupCheckin::getGroupId, groupId));
        memberMapper.delete(new LambdaQueryWrapper<BizStudyGroupMember>()
                .eq(BizStudyGroupMember::getGroupId, groupId));
        groupMapper.deleteById(groupId);
        return Result.success();
    }

    private String resolveUserName(Long userId, Map<Long, String> cache) {
        if (userId == null) {
            return "未知用户";
        }
        if (cache.containsKey(userId)) {
            return cache.get(userId);
        }
        SysUser user = sysUserService.getById(userId);
        String name = (user != null && user.getNickname() != null && !user.getNickname().trim().isEmpty())
                ? user.getNickname()
                : (user != null && user.getUsername() != null ? user.getUsername() : "用户#" + userId);
        cache.put(userId, name);
        return name;
    }
}
