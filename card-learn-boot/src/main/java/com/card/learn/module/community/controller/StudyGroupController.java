package com.card.learn.module.community.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.community.model.dto.StudyGroupCheckinDTO;
import com.card.learn.module.community.model.dto.StudyGroupCreateDTO;
import com.card.learn.module.community.model.vo.GroupCheerVO;
import com.card.learn.module.community.model.vo.GroupPresenceVO;
import com.card.learn.module.community.model.vo.GroupRankingVO;
import com.card.learn.module.community.model.vo.StudyGroupVO;
import com.card.learn.module.community.service.IStudyGroupService;
import com.card.learn.module.community.support.StudyGroupPresenceSupport;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 研友小组 / 自习室控制器（v2.1）
 */
@RestController
@RequestMapping("/community/groups")
@Api(tags = "研友自习室")
@RequiredArgsConstructor
public class StudyGroupController {

    private final IStudyGroupService studyGroupService;
    private final SecurityUtils securityUtils;
    private final StudyGroupPresenceSupport presenceSupport;

    @GetMapping
    @ApiOperation("查询公开或我加入的研友小组")
    public Result<List<StudyGroupVO>> listGroups(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "mineOnly", defaultValue = "false") boolean mineOnly) {
        return Result.success(studyGroupService.listGroups(
                securityUtils.getCurrentUserId(), subjectId, mineOnly));
    }

    @PostMapping
    @ApiOperation("创建研友自习室小组")
    public Result<StudyGroupVO> createGroup(@RequestBody StudyGroupCreateDTO dto) {
        return Result.success(studyGroupService.createGroup(securityUtils.getCurrentUserId(), dto));
    }

    @PostMapping("/join")
    @ApiOperation("通过小组ID或邀请码加入小组")
    public Result<StudyGroupVO> joinGroup(@RequestBody Map<String, Object> body) {
        Long groupId = body != null && body.get("groupId") != null
                ? Long.valueOf(body.get("groupId").toString()) : null;
        String inviteCode = body != null && body.get("inviteCode") != null
                ? body.get("inviteCode").toString() : null;
        return Result.success(studyGroupService.joinGroup(securityUtils.getCurrentUserId(), groupId, inviteCode));
    }

    @PostMapping("/{groupId}/leave")
    @ApiOperation("退出研友小组")
    public Result<Void> leaveGroup(@PathVariable Long groupId) {
        studyGroupService.leaveGroup(securityUtils.getCurrentUserId(), groupId);
        return Result.success();
    }

    @PostMapping("/{groupId}/checkin")
    @ApiOperation("小组每日学习打卡")
    public Result<Map<String, Object>> checkin(
            @PathVariable Long groupId,
            @RequestBody(required = false) StudyGroupCheckinDTO dto) {
        return Result.success(studyGroupService.checkin(securityUtils.getCurrentUserId(), groupId, dto));
    }

    @GetMapping("/{groupId}/ranking")
    @ApiOperation("查询小组近7天打卡排行榜")
    public Result<GroupRankingVO> getRanking(@PathVariable Long groupId) {
        return Result.success(studyGroupService.getWeeklyRanking(securityUtils.getCurrentUserId(), groupId));
    }

    @GetMapping("/{groupId}/presence")
    @ApiOperation("查询小组实时专注中的成员与剩余分钟数（v3.0）")
    public Result<GroupPresenceVO> presence(@PathVariable Long groupId) {
        return Result.success(presenceSupport.listPresence(securityUtils.getCurrentUserId(), groupId));
    }

    @PostMapping("/{groupId}/cheer")
    @ApiOperation("给正在专注的研友送出加油鼓励（1小时内同对同目标仅计1次，v3.0）")
    public Result<GroupCheerVO> cheer(@PathVariable Long groupId, @RequestBody Map<String, Object> body) {
        Long targetUserId = body != null && body.get("targetUserId") != null
                ? Long.valueOf(body.get("targetUserId").toString()) : null;
        return Result.success(presenceSupport.cheer(securityUtils.getCurrentUserId(), groupId, targetUserId));
    }
}
